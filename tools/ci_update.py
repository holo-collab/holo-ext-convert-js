#!/usr/bin/env python3
"""Incremental upstream checker, converter, and GitHub Release + repo-branch publisher for CI."""
import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import shlex
import shutil
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "tools"))

from holoconv import pipeline, repos as repo_mod, settings  # noqa: E402
import publish as pub  # noqa: E402


def load_exclusions():
    excluded = set()
    excl_file = ROOT / "tools" / "publish-excluded.txt"
    if excl_file.is_file():
        for line in excl_file.read_text().splitlines():
            pkg = line.split("#", 1)[0].strip()
            if pkg:
                excluded.add(pkg)
    dead_file = ROOT / "tools" / "publish-dead.txt"
    if dead_file.is_file():
        for line in dead_file.read_text().splitlines():
            if line.lstrip().startswith("#"):
                continue
            pkg = line.split("#", 1)[0].strip()
            if pkg:
                excluded.add(pkg)
    return excluded


def fetch_repo_branch_state():
    """Returns (published_by_pkg, failed_by_pkg) from origin/repo."""
    subprocess.run(["git", "-C", str(ROOT), "fetch", "origin", "repo"], check=False,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    published = {}
    for fn in ("index.json", "index-adult.json"):
        r = subprocess.run(["git", "-C", str(ROOT), "show", f"origin/repo:{fn}"],
                           capture_output=True, text=True)
        if r.returncode == 0 and r.stdout.strip():
            data = json.loads(r.stdout)
            for e in data.get("extensions", []):
                published[e["pkg"]] = e
    failed = {}
    r_fail = subprocess.run(["git", "-C", str(ROOT), "show", "origin/repo:.ci-failed.json"],
                            capture_output=True, text=True)
    if r_fail.returncode == 0 and r_fail.stdout.strip():
        try:
            failed = json.loads(r_fail.stdout)
        except Exception:
            failed = {}
    return published, failed


def fetch_all_upstreams(S, excluded, repo_filter=None):
    up_map = {}
    keys = [k for k in repo_mod.REPOS if not repo_filter or k in repo_filter]
    index_dir = S.work_dir / "index"
    index_dir.mkdir(parents=True, exist_ok=True)
    for k in keys:
        exts = repo_mod.fetch_index(repo_mod.REPOS[k], index_dir / f"{k}.json", refresh=True)
        for e in exts:
            if e.pkg in excluded:
                continue
            up_map[e.pkg] = e
    return up_map


def compute_diff(published, failed, up_map, excluded, converter_hash, full_rebuild=False,
                 pkgs_filter=None, retry_failed=False):
    to_convert = []
    for pkg, ext in sorted(up_map.items()):
        if pkgs_filter and pkg not in pkgs_filter:
            continue
        cur = published.get(pkg)
        up_ver_match = (cur is not None and cur.get("upstream_version") == ext.version)
        conv_match = (cur is not None and cur.get("converter") == converter_hash)
        if not pkgs_filter and up_ver_match and conv_match:
            continue
        f_rec = failed.get(pkg)
        if (not full_rebuild and not retry_failed and f_rec
                and f_rec.get("version") == ext.version
                and f_rec.get("converter") == converter_hash):
            continue
        # Prioritize missing / upstream-updated / previously-failed ahead of converter-only rebuilds.
        priority = 0 if (cur is None or not up_ver_match or f_rec is not None) else 1
        to_convert.append((priority, pkg, ext, cur.get("upstream_version") if cur else None))

    to_convert.sort(key=lambda t: (t[0], t[1]))
    to_convert = [(ext, old_v) for _, _, ext, old_v in to_convert]

    removed = []
    if not pkgs_filter:
        managed_upstreams = set(pub.UPSTREAM.values())
        for pkg, cur in sorted(published.items()):
            if cur.get("upstream") in managed_upstreams and (pkg in excluded or pkg not in up_map):
                removed.append(pkg)
    return to_convert, removed


def release_exists(repo, tag):
    r = subprocess.run(["gh", "release", "view", tag, "--repo", repo],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return r.returncode == 0


def allocate_tags(repo, base_tag, count):
    """Finds free release tag(s) starting from base_tag without colliding with existing releases."""
    tags = []
    suffix = 1
    while len(tags) < count:
        cand = base_tag if suffix == 1 else f"{base_tag}-{suffix}"
        if not release_exists(repo, cand):
            tags.append(cand)
        suffix += 1
    return tags


def gh_output(kv):
    out_path = os.environ.get("GITHUB_OUTPUT")
    if not out_path:
        return
    with open(out_path, "a") as f:
        for k, v in kv.items():
            f.write(f"{k}={v}\n")


def cmd_check(args):
    S = settings.load()
    excluded = load_exclusions()
    published, failed = fetch_repo_branch_state()
    repo_filter = set(args.repos.split(",")) if args.repos else None
    pkgs_filter = set(args.pkgs.split(",")) if args.pkgs else None
    up_map = fetch_all_upstreams(S, excluded, repo_filter=repo_filter)
    conv_id = pipeline.converter_id()
    to_convert, removed = compute_diff(
        published, failed, up_map, excluded, conv_id,
        full_rebuild=args.full_rebuild, pkgs_filter=pkgs_filter, retry_failed=args.retry_failed,
    )
    if args.limit and len(to_convert) > args.limit:
        to_convert = to_convert[:args.limit]

    plan = {
        "converter": conv_id,
        "published_count": len(published),
        "upstream_count": len(up_map),
        "to_convert": [
            {"repo": e.repo, "pkg": e.pkg, "name": e.name, "version": e.version, "old_version": old_v}
            for e, old_v in to_convert
        ],
        "removed": removed,
    }
    if args.plan_out:
        Path(args.plan_out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.plan_out).write_text(json.dumps(plan, indent=2, ensure_ascii=False))

    has_changes = bool(to_convert or removed)
    print(f"Published: {len(published)} | Upstream: {len(up_map)} | To convert: {len(to_convert)} | Removed: {len(removed)}")
    for item in plan["to_convert"][:30]:
        old_s = item["old_version"] or "NEW"
        print(f"  [{item['repo']}] {item['pkg']}: {old_s} -> {item['version']}")
    if len(plan["to_convert"]) > 30:
        print(f"  ... and {len(plan['to_convert']) - 30} more")
    if removed:
        print(f"  Removed/excluded: {', '.join(removed[:20])}" + (" ..." if len(removed) > 20 else ""))

    gh_output({
        "has_changes": "true" if has_changes else "false",
        "convert_count": str(len(to_convert)),
        "removed_count": str(len(removed)),
    })
    return 0


def cmd_run(args):
    S = settings.load()
    excluded = load_exclusions()
    published, failed = fetch_repo_branch_state()
    repo_filter = set(args.repos.split(",")) if args.repos else None
    pkgs_filter = set(args.pkgs.split(",")) if args.pkgs else None
    up_map = fetch_all_upstreams(S, excluded, repo_filter=repo_filter)
    conv_id = pipeline.converter_id()
    to_convert, removed = compute_diff(
        published, failed, up_map, excluded, conv_id,
        full_rebuild=args.full_rebuild, pkgs_filter=pkgs_filter, retry_failed=args.retry_failed,
    )
    if args.limit and len(to_convert) > args.limit:
        to_convert = to_convert[:args.limit]

    if not to_convert and not removed:
        print("Everything is already up to date.")
        return 0

    raw_out = S.out_dir / "_ci_raw"
    shutil.rmtree(raw_out, ignore_errors=True)
    raw_out.mkdir(parents=True, exist_ok=True)

    jobs = min(args.jobs or S.jobs, 6)
    S = S.for_batch(min(jobs, len(to_convert)))
    deadline = time.time() + args.max_minutes * 60 if args.max_minutes else None
    ok_items = []
    fail_items = []

    if to_convert:
        print(f"Converting {len(to_convert)} extensions with {jobs} workers "
              f"(TeaVM limit {S.teavm_jobs}, converter {conv_id})...",
              flush=True)

        def work(pair):
            ext, _old = pair
            if deadline and time.time() > deadline:
                return ext, None
            return ext, pipeline.convert_ext(S, ext, raw_out)

        with ThreadPoolExecutor(max_workers=jobs) as pool:
            futs = [pool.submit(work, pair) for pair in to_convert]
            done = 0
            for fut in as_completed(futs):
                ext, rec = fut.result()
                if rec is None:
                    continue
                done += 1
                if rec["status"] == "ok":
                    entry = dict(rec["entry"])
                    entry["_repo"] = ext.repo
                    ok_items.append(entry)
                    failed.pop(ext.pkg, None)
                    print(f"[{done}/{len(to_convert)}] OK   {ext.pkg} {ext.version} ({rec['seconds'].get('total')}s)", flush=True)
                else:
                    fail_items.append((ext, rec))
                    failed[ext.pkg] = {
                        "version": ext.version,
                        "converter": conv_id,
                        "category": rec.get("category"),
                        "detail": (rec.get("detail") or "")[:240],
                    }
                    print(f"[{done}/{len(to_convert)}] FAIL {ext.pkg} {ext.version}: {rec.get('category')} - {(rec.get('detail') or '')[:120]}", flush=True)

    # Prune stale failure entries for packages no longer upstream or resolved.
    for pkg in list(failed):
        if pkg not in up_map or pkg in excluded:
            failed.pop(pkg, None)

    stage = Path(args.staging).resolve()
    assets_dir = stage / "assets"
    repo_dir = stage / "repo"
    for d in (assets_dir, repo_dir):
        shutil.rmtree(d, ignore_errors=True)
        d.mkdir(parents=True, exist_ok=True)

    staged_entries = []
    for e in sorted(ok_items, key=lambda x: (x["_repo"], x["pkg"])):
        src = raw_out / e["module"]
        gz_name = e["module"].removesuffix(".js") + ".js.gz"
        dst = assets_dir / gz_name
        pub.squeeze(str(src), str(dst))
        if pub.unsqueeze_sha(str(dst)) != e["sha256"]:
            raise RuntimeError(f"gzip roundtrip mismatch for {e['pkg']}")
        out_e = {k: v for k, v in e.items() if k != "_repo"}
        out_e.update({
            "languages": sorted({s.get("lang", "") for s in e.get("sources", [])} - {""}) or [e.get("lang", "")],
            "module": gz_name,
            "sha256": pub.sha256(str(dst)),
            "size": os.path.getsize(dst),
            "upstream": pub.UPSTREAM.get(e["_repo"], e["_repo"]),
            "upstream_version": e["version"],
            "converter": conv_id,
            "encoding": "gzip",
            "unpacked_sha256": e["sha256"],
            "unpacked_size": e["size"],
        })
        staged_entries.append(out_e)

    gh_repo = f"{args.owner}/{args.repo_name}"
    today_tag = f"modules-{datetime.now(timezone.utc).strftime('%Y%m%d')}"
    chunks = [staged_entries[i:i + pub.MAX_ASSETS] for i in range(0, len(staged_entries), pub.MAX_ASSETS)]
    tags = allocate_tags(gh_repo, today_tag, len(chunks)) if chunks else []

    gh_base = f"https://github.com/{gh_repo}/releases/download"
    for ci, ch in enumerate(chunks):
        for e in ch:
            e["module"] = f"{gh_base}/{tags[ci]}/{e['module']}"

    # Always merge into published index so deadline-bounded or filtered runs never drop
    # unconverted extensions; excluded/deleted upstreams are pruned via `removed` below.
    merged = dict(published)
    for pkg in removed:
        merged.pop(pkg, None)
    for e in staged_entries:
        merged[e["pkg"]] = e

    sorted_all = sorted(merged.values(), key=lambda x: (x.get("upstream", ""), x["pkg"]))
    general = [e for e in sorted_all if not e.get("nsfw")]
    adult = [e for e in sorted_all if e.get("nsfw")]

    for fn, title, lst in (
        ("index.json", "Converted extensions", general),
        ("index-adult.json", "Converted extensions (adult)", adult),
    ):
        (repo_dir / fn).write_text(json.dumps(
            {"format": "holo-wasm-extensions", "version": 1, "name": title, "extensions": lst},
            indent=1, ensure_ascii=False,
        ))
    (repo_dir / ".ci-failed.json").write_text(json.dumps(failed, indent=1, sort_keys=True))

    # Sanity checks matching tools/publish.py
    for e in staged_entries:
        p = assets_dir / os.path.basename(e["module"])
        if not p.is_file() or pub.sha256(str(p)) != e["sha256"] or os.path.getsize(p) != e["size"]:
            raise RuntimeError(f"staged asset mismatch: {e['pkg']}")

    template = (ROOT / "RELEASE-NOTES.template.md").read_text()
    today_iso = datetime.now(timezone.utc).date().isoformat()
    idx_url = f"https://raw.githubusercontent.com/{gh_repo}/repo/index.json"
    notes_files = []
    for ci, ch in enumerate(chunks):
        rows = [
            f"| {os.path.basename(e['module'])} | {e['name']} | {e['pkg']} | {e['upstream_version']} | {e.get('kind') or 'manga'} | {'yes' if e.get('nsfw') else 'no'} |"
            for e in ch
        ]
        notes = template.replace("{{DATE}}", today_iso).replace("{{ROWS}}", "\n".join(rows)).replace("{{INDEX_ADDRESS}}", idx_url)
        if fail_items and ci == 0:
            notes += f"\n\nSkipped/failed upstream packages in this batch ({len(fail_items)}):\n"
            notes += "\n".join(f"- `{ex.pkg}` ({ex.version}): {rc.get('category')}" for ex, rc in fail_items[:50])
        nf = stage / f"release-notes-{tags[ci]}.md"
        nf.write_text(notes[:120_000])
        notes_files.append(nf)

    print(f"Summary: {len(staged_entries)} built OK, {len(fail_items)} failed, {len(removed)} removed; index total {len(general)} general + {len(adult)} adult.")

    if not staged_entries and not removed:
        if args.really:
            # Record failures on repo branch so identical broken APKs aren't retried every 6h.
            _push_repo_branch(repo_dir, args.owner, args.repo_name, ["index.json", "index-adult.json", ".ci-failed.json"])
        return 0

    if not args.really:
        print(f"[dry-run] Would create release(s): {tags}")
        print(f"[dry-run] Would push updated index.json ({len(general)}) & index-adult.json ({len(adult)}) to origin/repo")
        return 0

    for ci, ch in enumerate(chunks):
        files = [str(assets_dir / os.path.basename(e["module"])) for e in ch]
        subprocess.run([
            "gh", "release", "create", tags[ci], "--repo", gh_repo,
            "--title", f"Converted extensions {tags[ci]}",
            "--notes-file", str(notes_files[ci]),
        ], check=True)
        for i in range(0, len(files), 40):
            subprocess.run(["gh", "release", "upload", tags[ci], "--repo", gh_repo, "--clobber"] + files[i:i + 40], check=True)

    _push_repo_branch(repo_dir, args.owner, args.repo_name, ["index.json", "index-adult.json", ".ci-failed.json"])
    shutil.rmtree(raw_out, ignore_errors=True)
    return 0


def _push_repo_branch(repo_dir: Path, owner: str, repo_name: str, files_to_copy):
    wt = repo_dir.parent / "repo-branch"
    shutil.rmtree(wt, ignore_errors=True)
    subprocess.run(["git", "-C", str(ROOT), "worktree", "prune"], check=True)
    has_repo = subprocess.run(["git", "-C", str(ROOT), "ls-remote", "--exit-code", "--heads", "origin", "repo"],
                              stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0
    if has_repo:
        subprocess.run(["git", "-C", str(ROOT), "fetch", "origin", "repo"], check=True)
        subprocess.run(["git", "-C", str(ROOT), "worktree", "add", "--detach", str(wt), "FETCH_HEAD"], check=True)
    else:
        subprocess.run(["git", "-C", str(ROOT), "worktree", "add", "--detach", str(wt)], check=True)
        subprocess.run(["git", "-C", str(wt), "switch", "--orphan", "repo"], check=True)

    try:
        for fn in files_to_copy:
            src = repo_dir / fn
            if src.is_file():
                shutil.copyfile(src, wt / fn)
        subprocess.run(["git", "-C", str(wt), "add"] + files_to_copy, check=True)
        diff = subprocess.run(["git", "-C", str(wt), "diff", "--cached", "--quiet"]).returncode != 0
        if diff:
            subprocess.run(["git", "-C", str(wt), "commit", "-m", "Auto-update converted extension index"], check=True)
            subprocess.run(["git", "-C", str(wt), "push", "origin", "HEAD:refs/heads/repo"], check=True)
    finally:
        subprocess.run(["git", "-C", str(ROOT), "worktree", "remove", "--force", str(wt)], check=False)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    sub = ap.add_subparsers(dest="cmd", required=True)

    for name in ("check", "run"):
        sp = sub.add_parser(name)
        sp.add_argument("--repos", help="Comma-separated upstream repo keys (default: all)")
        sp.add_argument("--pkgs", help="Comma-separated exact package names")
        sp.add_argument("--full-rebuild", action="store_true")
        sp.add_argument("--retry-failed", action="store_true")
        sp.add_argument("--limit", type=int, default=0)
        if name == "check":
            sp.add_argument("--plan-out", help="Write JSON diff plan")
            sp.set_defaults(fn=cmd_check)
        else:
            sp.add_argument("--owner", default="holo-collab")
            sp.add_argument("--repo-name", default="holo-ext-convert-js")
            sp.add_argument("--staging", default=str(ROOT / "work" / "ci_publish"))
            sp.add_argument("--jobs", type=int, default=4)
            sp.add_argument("--max-minutes", type=int, default=280)
            sp.add_argument("--really", action="store_true")
            sp.set_defaults(fn=cmd_run)

    a = ap.parse_args()
    return a.fn(a)


if __name__ == "__main__":
    sys.exit(main())
