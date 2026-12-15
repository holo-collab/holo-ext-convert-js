"""Static size of a whole repository: downloads every extension's jar (small, cached, a few at a time),
runs the class scan over each and writes scan-all.json and a summary."""
import json
import time
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from . import report, scan
from .util import download


def fetch_jars(S, exts, jar_dir, workers=4, pause=0.2):
    """Downloads the jar of each extension that is not in the cache yet. Returns {pkg: error text}."""
    jar_dir.mkdir(parents=True, exist_ok=True)
    errors = {}

    def one(e):
        dest = jar_dir / f"{e.pkg}-{e.version}.jar"
        if dest.exists() and dest.stat().st_size > 0:
            return
        if not e.jar_url:
            errors[e.pkg] = "no jar address"
            return
        for attempt in range(3):
            try:
                download(e.jar_url, dest, S.t_download)
                time.sleep(pause)
                return
            except Exception as ex:
                err = str(ex)
                time.sleep(2 * (attempt + 1))
        errors[e.pkg] = err

    with ThreadPoolExecutor(workers) as pool:
        list(pool.map(one, exts))
    return errors


def scan_all(S, exts, jar_dir, out_file, workers=4):
    errors = fetch_jars(S, exts, jar_dir, workers)
    have = scan.known_classes(S)
    rows = []
    for e in exts:
        jar = jar_dir / f"{e.pkg}-{e.version}.jar"
        row = {"pkg": e.pkg, "name": e.name, "version": e.version, "lang": e.lang, "langs": sorted(set(e.langs)),
               "nsfw": e.nsfw, "content_warning": e.content_warning}
        if not jar.exists():
            row["error"] = errors.get(e.pkg, "jar missing")
        else:
            try:
                row["missing"] = [c.replace("/", ".") for c in scan.unresolved(S, jar, have)]
                row["predicted_ok"] = not row["missing"]
            except Exception as ex:
                row["error"] = f"scan failed: {ex}"
        rows.append(row)
    doc = {"repo": "keiyoushi", "listed": len(exts), "converter_has": len(have), "extensions": rows}
    out_file.write_text(json.dumps(doc, indent=1, ensure_ascii=False) + "\n")
    return doc


def summary(doc):
    rows = [r for r in doc["extensions"] if "error" not in r]
    bad = [r for r in doc["extensions"] if "error" in r]
    recs = {r["pkg"]: {"pkg": r["pkg"], "missing": {"classes": r["missing"], "methods": [], "fields": []}}
            for r in rows if r["missing"]}
    lines = [f"Extensions listed: {doc['listed']}; scanned: {len(rows)}; not scanned: {len(bad)}", ""]

    def group(sel):
        g = [r for r in rows if sel(r)]
        ok = sum(1 for r in g if r["predicted_ok"])
        return len(g), ok

    def lang_key(r):
        return "English" if r["lang"] == "en" else ("multi-language (all)" if r["lang"] == "all" else "other")
    lines += ["## Predicted to convert as the tool stands", "",
              "| group | extensions | predicted to convert | not |", "| --- | --- | --- | --- |"]
    for label, sel in [
        ("all", lambda r: True),
        ("English", lambda r: lang_key(r) == "English"),
        ("multi-language (lang = all)", lambda r: lang_key(r) == "multi-language (all)"),
        ("other single language", lambda r: lang_key(r) == "other"),
        ("adult (repository mark NSFW)", lambda r: r["nsfw"] == 1),
        ("mixed content mark", lambda r: r["content_warning"] == "CONTENT_WARNING_MIXED"),
        ("not adult, not mixed", lambda r: r["content_warning"] == "CONTENT_WARNING_SAFE"),
    ]:
        n, ok = group(sel)
        lines.append(f"| {label} | {n} | {ok} | {n - ok} |")
    # areas
    sets = {k: {c.split("$")[0] for c in v["missing"]["classes"]} for k, v in recs.items()}
    by_pkg = {r["pkg"]: r for r in rows}
    need = Counter()
    only = Counter()
    for k, v in sets.items():
        fams = {report.family_of(c) for c in v}
        for f in fams:
            need[f] += 1
        if len(fams) == 1:
            only[next(iter(fams))] += 1
    lines += ["", "## Missing areas, ranked", "",
              "Unlocked alone = extensions whose only missing area is this one. Needs it = extensions that need it at all.",
              "", "| area | unlocked alone | needs it | of which English | of which adult |", "| --- | --- | --- | --- | --- |"]
    for f, n in sorted(need.items(), key=lambda x: (-only[x[0]], -x[1], x[0])):
        pk = [k for k, v in sets.items() if f in {report.family_of(c) for c in v}]
        en = sum(1 for k in pk if by_pkg[k]["lang"] == "en")
        ad = sum(1 for k in pk if by_pkg[k]["nsfw"] == 1)
        lines.append(f"| {f} | {only[f]} | {n} | {en} | {ad} |")
    lines += ["", "## Missing classes, most useful first (greedy)", "",
              "| class | extensions that name it | newly unlocked | unlocked so far |", "| --- | --- | --- | --- |"]
    for c, n, o, t in report.missing_ranking(recs)[:30]:
        lines.append(f"| {c} | {n} | {o} | {t} |")
    if bad:
        lines += ["", "## Not scanned", ""] + [f"- {r['pkg']}: {r['error']}" for r in bad[:30]]
    return "\n".join(lines) + "\n"
