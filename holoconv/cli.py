import argparse
import os
import json
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

from . import pipeline, report, settings
from .repos import REPOS, fetch_index
from .state import State
from .util import StepFailed, free_gb


def load_exts(S, repo_key, refresh=True):
    repo = REPOS[repo_key]
    return fetch_index(repo, S.work_dir / "index" / f"{repo_key}.json", refresh=refresh)


def find_ext(exts, what):
    hit = [e for e in exts if e.pkg == what] or [e for e in exts if e.pkg.endswith("." + what)] \
        or [e for e in exts if e.name.lower() == what.lower()]
    if len(hit) != 1:
        raise SystemExit(f"{what!r}: {len(hit)} matches in the index" + (": " + ", ".join(e.pkg for e in hit[:8]) if hit else ""))
    return hit[0]


def cmd_setup(S, a):
    from .setup import setup
    setup(S)
    if S.app_crate:
        t = (settings.ROOT / "runner" / "Cargo.toml.in").read_text().replace("@APP_CRATE@", str(S.app_crate))
        (settings.ROOT / "runner" / "Cargo.toml").write_text(t)
        import subprocess
        import shutil
        cargo = shutil.which("cargo") or str(Path.home() / ".cargo" / "bin" / "cargo")
        r = subprocess.run([cargo, "build", "--release"], cwd=settings.ROOT / "runner")
        if r.returncode:
            raise SystemExit("the check runner did not build")
    else:
        print("no app_crate setting: the check runner was not built")


def cmd_convert_one(S, a):
    repo_key = a.repo
    exts = load_exts(S, repo_key, refresh=not a.cached_index)
    e = find_ext(exts, a.extension)
    out_repo = S.out_dir / repo_key
    rec = pipeline.convert_ext(S, e, out_repo, keep_build=a.keep_build)
    st = State(out_repo)
    st.put(rec)
    report.write_index(out_repo, st.records, f"Holo converted extensions ({repo_key})")
    print(json.dumps({k: rec.get(k) for k in ("pkg", "version", "status", "category", "detail", "module", "module_bytes", "seconds")}, indent=1))
    if rec["status"] == "ok":
        print("index entry:", json.dumps(rec["entry"], ensure_ascii=False))
    return 0 if rec["status"] == "ok" else 1


def cmd_check_one(S, a):
    res = pipeline.check_module(S, Path(a.module), live=a.live_popular, lang=a.lang)
    if a.json:
        print(json.dumps(res, ensure_ascii=False))
    else:
        print("stage:", res.get("stage"), "| version:", res.get("version"), "| sources:", len(res.get("sources", [])),
              "| load+version ms:", res.get("ms_since_start"))
        for s in res.get("sources", [])[:5]:
            print("  ", s["id"], s["lang"], s["name"])
        if res.get("error"):
            print("error:", res["error"])
        if "live" in res:
            print("live popular:", res["live"])
    return 0 if res.get("stage") == "ok" else 1


def cmd_contract(S, a):
    """Runs the runtime-3 commands (filters, search with filters, settings, setsetting) against a module and checks
    every answer against the agreed format. --live also lets the filtered search use the network (one call)."""
    from . import contract
    res = contract.contract_run(S.runner_bin(), a.module, a.lang, live=a.live, search_query=a.query)
    for name, r in res.items():
        print(("PASS " if r["ok"] else "FAIL ") + name + (f"  [{r['note']}]" if r["note"] else ""))
        for p in r["problems"][:4]:
            print("     " + p[:300])
    if a.json:
        print(json.dumps(res, ensure_ascii=False))
    return 0 if all(r["ok"] for r in res.values()) else 1


def cmd_contract_all(S, a):
    """The offline contract run on every module of a converted folder (index.json), a few at a time. Writes one JSON line
    per module to --out and prints how many passed each check, with the failure texts that came up most."""
    from concurrent.futures import ThreadPoolExecutor
    from collections import Counter, defaultdict
    from . import contract
    folder = Path(a.folder)
    entries = json.loads((folder / "index.json").read_text())["extensions"]

    def one(e):
        langs = [x["lang"] for x in e.get("sources", [])]
        lang = "en" if "en" in langs else (langs[0] if langs else e["lang"])
        try:
            run = contract.anime_run if e.get("kind") == "anime" else contract.contract_run
            res = run(S.runner_bin(), folder / e["module"], lang, live=False)
        except Exception as ex:
            res = {"run": {"ok": False, "problems": [f"{type(ex).__name__}: {ex}"[:300]], "note": ""}}
        return {"pkg": e["pkg"], "lang": lang, "kind": e.get("kind", "manga"), "results": res}

    rows = []
    with ThreadPoolExecutor(max_workers=max(1, min(a.jobs, 4))) as pool, open(a.out, "w") as out:
        for r in pool.map(one, entries):
            rows.append(r)
            out.write(json.dumps(r, ensure_ascii=False) + "\n")
            out.flush()
    names = ["version", "sources", "filters", "filters_same_every_time", "search_without_filters", "search_with_filters", "settings", "setsetting", "cover"]
    print(f"{len(rows)} modules")
    groups = defaultdict(Counter)
    for n in names:
        have = [r for r in rows if n in r["results"]]
        bad = [r for r in have if not r["results"][n]["ok"]]
        print(f"  {n}: {len(have) - len(bad)} pass, {len(bad)} fail" + (f", {len(rows) - len(have)} not run" if len(have) != len(rows) else ""))
        for r in bad:
            groups[n][(r["results"][n]["problems"] or ["?"])[0][:110]] += 1
    for n, c in groups.items():
        print(f"failures of {n}:")
        for text, k in c.most_common(6):
            print(f"    {k} x {text}")
    return 0


def cmd_chain_check(S, a):
    """The manga chain (popular, search, details, chapters, pages) with the network, each answer checked for its format."""
    from . import contract
    res = contract.manga_chain(S.runner_bin(), a.module, a.lang, query=a.query)
    for name, r in res.items():
        print(("PASS " if r["ok"] else "FAIL ") + name + (f"  [{r['note']}]" if r["note"] else ""))
        for p in r["problems"][:4]:
            print("     " + p[:300])
    return 0 if all(r["ok"] for r in res.values()) else 1


def cmd_anime_check(S, a):
    """The anime chain (list, details, episodes, video list) against an anime module, each answer checked against the
    agreed format. Stops at the list of video addresses: nothing is downloaded or played."""
    from . import contract
    res = contract.anime_run(S.runner_bin(), a.module, a.lang, live=a.live, episode_index=a.episode, media=a.media)
    for name, r in res.items():
        print(("PASS " if r["ok"] else "FAIL ") + name + (f"  [{r['note']}]" if r["note"] else ""))
        for p in r["problems"][:4]:
            print("     " + p[:300])
    return 0 if all(r["ok"] for r in res.values()) else 1


def cmd_verify_index(S, a):
    import subprocess
    r = subprocess.run([str(S.runner_bin()), "--verify-index", a.index], capture_output=True, text=True)
    print(r.stdout.strip())
    try:
        return 0 if json.loads(r.stdout.strip().splitlines()[-1]).get("ok") else 1
    except Exception:
        return 1


def cmd_scan(S, a):
    """Lists classes a jar refers to that the converter's runtime does not have (a quick static estimate)."""
    from . import scan
    for c in scan.unresolved(S, a.jar):
        print(c.replace("/", "."))
    return 0


def cmd_scan_all(S, a):
    """Downloads every jar of a repository (cached) and scans them all: no building."""
    from . import scanall
    exts = load_exts(S, a.repo, refresh=not a.cached_index)
    out_repo = S.out_dir / a.repo
    out_repo.mkdir(parents=True, exist_ok=True)
    doc = scanall.scan_all(S, exts, S.work_dir / "jars" / a.repo, out_repo / "scan-all.json", workers=min(a.workers, 4))
    text = scanall.summary(doc)
    (out_repo / "scan-all.md").write_text(text)
    print(text)
    return 0


def cmd_selftest(S, a):
    """Builds the self-test module (the stand-ins, checked against standard test vectors) and runs it offline."""
    from . import selftest
    log = S.work_dir / "logs" / "selftest.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    if a.jvm:
        rows, out = selftest.jvm(S, log)
        for r in rows or [out[-1500:]]:
            print(r)
        return 0 if rows and all(r.startswith("PASS") for r in rows) else 1
    if a.anime:
        rows, wasm = selftest.anime(S, log, Path(a.module) if a.module else None)
        bad = [r for r in rows if not r.startswith("PASS")]
        for r in rows:
            print(r)
        print(f"{len(rows) - len(bad)} passed, {len(bad)} failed ({wasm})")
        return 1 if bad or not rows else 0
    wasm = Path(a.module) if a.module else None
    rows, wasm = selftest.run(S, log, wasm)
    rows += selftest.contract(S, wasm)
    bad = [r for r in rows if not r.startswith("PASS")]
    for r in rows:
        print(r)
    print(f"{len(rows) - len(bad)} passed, {len(bad)} failed ({wasm})")
    return 1 if bad or not rows else 0


def cmd_report(S, a):
    """Writes index.json, report.json and report.md again from the state file (no conversion)."""
    out_repo = S.out_dir / a.repo
    st = State(out_repo)
    exts = load_exts(S, a.repo, refresh=False)
    current = {e.pkg: e.version for e in exts}
    recs = {k: v for k, v in st.records.items() if current.get(k) == v["version"]}
    report.write_index(out_repo, recs, f"Holo converted extensions ({a.repo})")
    report.write_reports(out_repo, recs, a.repo, total_listed=len(exts))
    print(f"{len(recs)} records")
    return 0


def select(S, exts, a, st):
    todo = exts
    if a.pkgs:
        want = set(Path(a.pkgs).read_text().split()) if Path(a.pkgs).exists() else set(a.pkgs.split(","))
        order = {k: i for i, k in enumerate(Path(a.pkgs).read_text().split())} if Path(a.pkgs).exists() else {}
        todo = [e for e in todo if e.pkg in want]
        if order:
            todo.sort(key=lambda e: order.get(e.pkg, 0))      # a package file also sets the order of work
    cid = pipeline.converter_id()
    if a.only_changed:
        todo = [e for e in todo if st.needs_work(e, cid, a.retry_failed)]
    if a.limit:
        todo = todo[:a.limit]
    return todo


def cmd_convert_all(S, a):
    repo_key = a.repo
    exts = load_exts(S, repo_key, refresh=not a.cached_index)
    out_repo = S.out_dir / repo_key
    out_repo.mkdir(parents=True, exist_ok=True)
    st = State(out_repo)
    todo = select(S, exts, a, st)
    jobs = min(a.jobs or S.jobs, int(os.environ.get("HOLO_MAX_JOBS", "6")))
    S = S.for_batch(min(jobs, len(todo)))
    print(f"{len(exts)} listed, {len(todo)} to convert, {jobs} at a time "
          f"(TeaVM limit {S.teavm_jobs})", flush=True)
    deadline = time.time() + a.max_minutes * 60 if a.max_minutes else None
    t0 = time.time()
    done = 0
    stopped = None

    def work(e):
        if deadline and time.time() > deadline:
            return e, None
        if free_gb(S.work_dir) < S.min_free_gb:
            return e, "disk"
        return e, pipeline.convert_ext(S, e, out_repo)

    with ThreadPoolExecutor(jobs) as ex:
        futs = [ex.submit(work, e) for e in todo]
        for f in as_completed(futs):
            e, rec = f.result()
            if rec is None or rec == "disk":
                stopped = stopped or ("time limit reached" if rec is None else "free disk below the limit")
                continue
            st.put(rec)
            done += 1
            print(f"[{done}/{len(todo)}] {e.pkg} {e.version}: {rec['status']}"
                  + (f" ({rec['category']}: {(rec['detail'] or '')[:90]})" if rec["status"] != "ok" else "")
                  + f" {rec['seconds'].get('total')} s", flush=True)
            if done % 10 == 0:
                report.write_index(out_repo, st.records, f"Holo converted extensions ({repo_key})")
    # only extensions of the current index count in the index and reports
    current = {e.pkg: e.version for e in exts}
    recs = {k: v for k, v in st.records.items() if current.get(k) == v["version"]}
    report.write_index(out_repo, recs, f"Holo converted extensions ({repo_key})")
    report.write_reports(out_repo, recs, repo_key, total_listed=len(exts))
    print(f"done in {int(time.time() - t0)} s; {len(recs)} recorded" + (f"; stopped early: {stopped}" if stopped else ""))
    return 0


def sample_list(exts, wellknown, even_n):
    """The fixed sample rule: the well-known extensions present in the index, then [even_n] more picked
    evenly across the rest sorted by name (the middle of each of [even_n] equal slices)."""
    by_pkg_suffix = {}
    for e in exts:
        by_pkg_suffix.setdefault(e.pkg.rsplit(".", 1)[-1], []).append(e)
    chosen = []
    for key in wellknown:
        hit = [e for e in exts if e.pkg == key or e.pkg.endswith("." + key)]
        if hit:
            chosen.append(hit[0])
    rest = sorted((e for e in exts if e not in chosen), key=lambda e: (e.name.lower(), e.pkg))
    n = len(rest)
    even = [rest[int((i + 0.5) * n / even_n)] for i in range(even_n)] if even_n else []
    return chosen, even


def cmd_sample(S, a):
    exts = load_exts(S, a.repo, refresh=not a.cached_index)
    well = [w.strip() for w in (Path(a.wellknown).read_text().split() if Path(a.wellknown).exists() else a.wellknown.split(",")) if w.strip()] if a.wellknown else []
    chosen, even = sample_list(exts, well, a.even)
    print(f"{a.repo}: {len(exts)} listed; well-known {len(chosen)}, even {len(even)}", file=sys.stderr)
    for e in chosen + even:
        print(e.pkg)
    return 0


def main(argv=None):
    S = settings.load()
    p = argparse.ArgumentParser(prog="holo-convert")
    sub = p.add_subparsers(dest="cmd", required=True)
    sp = sub.add_parser("setup", help="fetch tools, build the check runner")
    sp.set_defaults(fn=cmd_setup)
    sp = sub.add_parser("convert-one")
    sp.add_argument("extension", help="package name, its last part, or the extension's name")
    sp.add_argument("--repo", default="keiyoushi", choices=list(REPOS))
    sp.add_argument("--keep-build", action="store_true")
    sp.add_argument("--cached-index", action="store_true")
    sp.set_defaults(fn=cmd_convert_one)
    sp = sub.add_parser("check-one")
    sp.add_argument("module")
    sp.add_argument("--live-popular", action="store_true", help="also ONE live popular call (network)")
    sp.add_argument("--lang")
    sp.add_argument("--json", action="store_true")
    sp.set_defaults(fn=cmd_check_one)
    sp = sub.add_parser("convert-all")
    sp.add_argument("repo", choices=list(REPOS))
    sp.add_argument("--only-changed", action="store_true")
    sp.add_argument("--retry-failed", action="store_true")
    sp.add_argument("--pkgs", help="file of package names or a comma list: only these")
    sp.add_argument("--limit", type=int)
    sp.add_argument("--jobs", type=int)
    sp.add_argument("--max-minutes", type=float)
    sp.add_argument("--cached-index", action="store_true")
    sp.set_defaults(fn=cmd_convert_all)
    sp = sub.add_parser("scan", help="static estimate: classes a jar needs that the runtime lacks")
    sp.add_argument("jar")
    sp.set_defaults(fn=cmd_scan)
    sp = sub.add_parser("scan-all", help="download all jars (cached, 4 at a time at most) and scan them; no building")
    sp.add_argument("repo", choices=list(REPOS))
    sp.add_argument("--workers", type=int, default=4)
    sp.add_argument("--cached-index", action="store_true")
    sp.set_defaults(fn=cmd_scan_all)
    sp = sub.add_parser("contract", help="check a module's filters/search/settings/setsetting answers against the runtime-3 format")
    sp.add_argument("module")
    sp.add_argument("--lang", default="en")
    sp.add_argument("--live", action="store_true", help="allow network (the filtered search)")
    sp.add_argument("--query", default="a")
    sp.add_argument("--json", action="store_true")
    sp.set_defaults(fn=cmd_contract)
    sp = sub.add_parser("contract-all", help="offline contract run on every module of a converted folder")
    sp.add_argument("folder")
    sp.add_argument("--out", required=True, help="file for one JSON line per module")
    sp.add_argument("--jobs", type=int, default=3)
    sp.set_defaults(fn=cmd_contract_all)
    sp = sub.add_parser("chain-check", help="manga chain with the network: popular, search, details, chapters, pages")
    sp.add_argument("module")
    sp.add_argument("--lang", default="en")
    sp.add_argument("--query", default="a")
    sp.set_defaults(fn=cmd_chain_check)
    sp = sub.add_parser("anime-check", help="run the anime chain (list, details, episodes, video list) against an anime module")
    sp.add_argument("module")
    sp.add_argument("--lang", default="en")
    sp.add_argument("--live", action="store_true", help="use the network (about six calls to the site)")
    sp.add_argument("--episode", type=int, default=0, help="which episode of the list to ask videos for (0 = the newest)")
    sp.add_argument("--media", action="store_true", help="also ask the first video address once (with the video's own headers) for its type")
    sp.set_defaults(fn=cmd_anime_check)
    sp = sub.add_parser("selftest", help="build and run the stand-in self-test module (offline)")
    sp.add_argument("--module", help="run an already built self-test module")
    sp.add_argument("--anime", action="store_true", help="build and run the fake anime extension instead (the anime commands, offline)")
    sp.add_argument("--jvm", action="store_true", help="run the checks on a normal JVM instead (real JDK classes)")
    sp.set_defaults(fn=cmd_selftest)
    sp = sub.add_parser("report", help="rewrite index and reports from the state file")
    sp.add_argument("repo", choices=list(REPOS))
    sp.set_defaults(fn=cmd_report)
    sp = sub.add_parser("verify-index", help="read an index.json with the app's own reader")
    sp.add_argument("index")
    sp.set_defaults(fn=cmd_verify_index)
    sp = sub.add_parser("sample", help="print the package names of the sample")
    sp.add_argument("repo", choices=list(REPOS))
    sp.add_argument("--wellknown", default="", help="comma list of package name endings")
    sp.add_argument("--even", type=int, default=40)
    sp.add_argument("--cached-index", action="store_true")
    sp.set_defaults(fn=cmd_sample)
    a = p.parse_args(argv)
    try:
        return a.fn(S, a)
    except StepFailed as e:
        print(f"{e.category}: {e.detail}", file=sys.stderr)
        return 2
