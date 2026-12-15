"""Writes index.json, report.json and report.md of a repository run from its state."""
import json
import os
from collections import Counter, defaultdict
from pathlib import Path

INDEX_FORMAT = "holo-wasm-extensions"


def write_index(out_repo: Path, records, name):
    entries = [r["entry"] for r in records.values() if r["status"] == "ok" and (out_repo / r["module"]).exists()]
    entries.sort(key=lambda e: (e["name"].lower(), e["pkg"]))
    doc = {"format": INDEX_FORMAT, "version": 1, "name": name, "extensions": entries}
    tmp = out_repo / "index.json.tmp"
    tmp.write_text(json.dumps(doc, indent=1, ensure_ascii=False) + "\n")
    os.replace(tmp, out_repo / "index.json")
    # modules of older versions are no longer listed
    keep = {e["module"] for e in entries}
    for p in out_repo.glob("*.js"):
        if p.name not in keep:
            p.unlink()
    return entries


def _missing_sets(records):
    """Per failed extension: the set of missing classes (a missing method or field counts as its class)."""
    out = {}
    for r in records.values():
        m = r.get("missing")
        if not m:
            continue
        classes = set(m.get("classes", []))
        for x in m.get("methods", []) + m.get("fields", []):
            classes.add(x.rsplit(".", 1)[0].split("$")[0])
        out[r["pkg"]] = {c.split("$")[0] for c in classes}
    return out


def missing_ranking(records):
    """Missing stand-ins, in the order a person should build them. Class level (a method or field of a
    class counts as that class). Greedy: each next class is the one that, added to those before it,
    unlocks the most extensions (an extension is unlocked when every class it misses is built); ties by how many
    extensions mention the class. Rows: (class, extensions mentioning it, extensions newly unlocked, unlocked so far).
    This only counts what TeaVM reported: a built stand-in can expose a new missing one behind it."""
    sets = _missing_sets(records)
    mention = Counter(c for v in sets.values() for c in v)
    built = set()
    left = dict(sets)
    rows = []
    total = 0
    while left and len(rows) < 40:
        best = None
        for c in mention:
            if c in built:
                continue
            gain = sum(1 for v in left.values() if v <= built | {c})
            key = (gain, mention[c])
            if best is None or key > best[0]:
                best = (key, c)
        if best is None:
            break
        gain, c = best[0][0], best[1]
        built.add(c)
        unlocked = [k for k, v in left.items() if v <= built]
        for k in unlocked:
            del left[k]
        total += len(unlocked)
        rows.append((c, mention[c], len(unlocked), total))
    return rows


FAMILIES = [
    ("android.graphics", "pictures (android.graphics: Bitmap, BitmapFactory, Canvas, Rect, Paint, Typeface)"),
    ("android.media", "pictures (android.graphics: Bitmap, BitmapFactory, Canvas, Rect, Paint, Typeface)"),
    ("android.text", "text layout (android.text: Html, StaticLayout, TextPaint)"),
    ("android.webkit", "web view (WebView, ViewGroup, CookieManager)"),
    ("android.content", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.app", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.widget", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.util", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.hardware", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.os", "Android screens and resources (Dialog, Resources, DisplayMetrics)"),
    ("android.icu", "Android ICU text (Collator, BreakIterator)"),
    ("tachiyomi.decoder", "pictures (android.graphics: Bitmap, BitmapFactory, Canvas, Rect, Paint, Typeface)"),
    ("ca.mpreg", "pictures (android.graphics: Bitmap, BitmapFactory, Canvas, Rect, Paint, Typeface)"),
    ("me.zhanghai", "archive library (libarchive)"),
    ("org.w3c", "XML (DOM) and server-side Java (javax.el, GSS)"),
    ("javax.xml", "XML (DOM) and server-side Java (javax.el, GSS)"),
    ("javax.el", "XML (DOM) and server-side Java (javax.el, GSS)"),
    ("org.ietf", "XML (DOM) and server-side Java (javax.el, GSS)"),
    ("javax.security", "XML (DOM) and server-side Java (javax.el, GSS)"),
    ("android.view", "web view (WebView, ViewGroup, CookieManager)"),
    ("javax.crypto", "crypto (Cipher, Mac, MessageDigest, key classes)"),
    ("java.security", "crypto (Cipher, Mac, MessageDigest, key classes)"),
    ("app.cash.quickjs", "JavaScript engine (QuickJS)"),
    ("javax.net", "TLS settings (SSLContext)"),
    ("java.util.concurrent", "thread pools"),
    ("dalvik", "dynamic class loading"),
    ("okhttp3", "OkHttp client details"),
    ("eu.kanade.tachiyomi.animesource", "anime extension API"),
    ("eu.kanade.tachiyomi.network", "extension network helpers"),
    ("eu.kanade.tachiyomi.util", "extension helpers"),
]


def family_of(cls):
    for prefix, name in FAMILIES:
        if cls.startswith(prefix):
            return name
    return "other (" + cls + ")"


def family_table(records):
    """Missing things grouped by area: (area, extensions that need it, extensions blocked by this area only)."""
    sets = _missing_sets(records)
    need = Counter()
    only = Counter()
    for v in sets.values():
        fams = {family_of(c) for c in v}
        for f in fams:
            need[f] += 1
        if len(fams) == 1:
            only[next(iter(fams))] += 1
    return sorted(((f, n, only[f]) for f, n in need.items()), key=lambda x: (-x[2], -x[1], x[0]))


def write_reports(out_repo: Path, records, repo_key, total_listed=None):
    recs = sorted(records.values(), key=lambda r: r["pkg"])
    lines = []
    for r in recs:
        lines.append(json.dumps({k: r.get(k) for k in (
            "pkg", "name", "version", "status", "category", "detail", "module_bytes", "jar_bytes", "apk_bytes",
            "jar_from", "load_ms", "sources_match_repository", "seconds", "missing", "live", "converter")
            if r.get(k) is not None}, ensure_ascii=False))
    (out_repo / "report.json").write_text("[\n" + ",\n".join(lines) + "\n]\n")
    st = Counter(r["status"] for r in recs)
    cat = Counter(r["category"] for r in recs if r["status"] != "ok")
    md = [f"# Conversion report: {repo_key}", "", f"Extensions tried: {len(recs)}" + (f" (of {total_listed} listed)" if total_listed else ""), "",
          "## By status", ""] + [f"- {k}: {v}" for k, v in sorted(st.items())] + ["", "## By failure category", ""]
    md += [f"- {k}: {v}" for k, v in cat.most_common()] or ["- none"]
    rank = missing_ranking(recs_dict(recs))
    md += ["", "## Missing areas", "", "Columns: area, extensions that need it, extensions blocked by this area alone (built, they would no longer be blocked by what TeaVM reported).", ""]
    md += [f"- {f}: {n}, {o}" for f, n, o in family_table(recs_dict(recs))] or ["- none"]
    md += ["", "## Missing stand-ins, most useful first", "",
           "In the order to build them. Columns: class, extensions that name it, extensions it unlocks as the next one built, unlocked so far.", ""]
    md += [f"- {c}: {n}, {o}, {t}" for c, n, o, t in rank[:25]] or ["- none"]
    (out_repo / "report.md").write_text("\n".join(md) + "\n")


def recs_dict(recs):
    return {r["pkg"]: r for r in recs}
