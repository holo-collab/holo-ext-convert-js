"""Builds the stand-in self-test module and runs it offline through the check runner.

The test source (tests/selftest/*.kt) is a tiny fake extension whose "popular" answer is the list of
checks, one title per check: "PASS name" or "FAIL name: reason". The same source also runs on a normal
JVM (gradle jvmRun) where the real JDK classes answer, which checks the expected values themselves."""
import json
import shutil
import subprocess

from . import steps
from .settings import ROOT
from .util import StepFailed, rmtree
from .util import run as run_cmd


def prepare(S, as_jar):
    """Copies the shim and the test source into work/selftest. as_jar: the tests are a source set of their own
    (built into a jar, rewritten by the call-site rewriter like a real extension); otherwise part of the module."""
    bdir = S.work_dir / "selftest"
    rmtree(bdir)
    conv = bdir / "conv"
    shutil.copytree(ROOT / "shim" / "conv", conv, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin"))
    (bdir / "jar-patched").mkdir(parents=True)
    (conv / "src/main/kotlin/probe/TypeTable.kt").write_text(
        "package probe\n\nobject TypeTable {\n    @JvmStatic fun superTypeArgument(c: Class<*>): java.lang.reflect.Type? = null\n}\n")
    (conv / "src/main/resources/assets").mkdir(parents=True, exist_ok=True)
    (conv / "src/main/resources/assets/selftest.properties").write_text("greeting=hello-asset\n")
    (conv / "src/main/resources/probe-resources.txt").write_text("assets/selftest.properties\n")
    set_entry(conv, as_jar is False)
    dst = conv / ("src/selftest/kotlin/selftest" if as_jar else "src/main/kotlin/selftest")
    dst.mkdir(parents=True)
    for f in (ROOT / "tests" / "selftest").glob("*.kt"):
        shutil.copy(f, dst / f.name)
    return bdir


def set_entry(conv, real, anime=False):
    body = ("new selftest.AnimeSelfTestSource()" if anime else "new selftest.SelfTestSource()") if real else "null"
    (conv / "src/main/java/probe/EntryClass.java").write_text(
        f"package probe;\n\npublic final class EntryClass {{\n    public static final boolean ANIME = {'true' if anime else 'false'};\n    public static Object create() {{ return {body}; }}\n}}\n")


def jvm(S, log):
    """Runs the same checks on a normal JVM, where the real JDK classes answer (checks the expected values)."""
    from .setup import gradle
    bdir = prepare(S, as_jar=False)
    rc, out = gradle(["jvmRun", "-Pcmds=popular en 1"], bdir / "conv", 900, log, S)
    if rc is None:
        raise StepFailed("timeout", "the JVM run took more than 900 s")
    rows = [l.split("\t")[1].replace("\\n", " ") for l in out.splitlines() if l.startswith("/\t")]
    return rows, out


def build(S, log, anime=False):
    from .setup import gradle
    bdir = prepare(S, as_jar=True)
    conv = bdir / "conv"
    t = S.tools
    # 1. the tests as a jar (the entry class is a placeholder while compiling it)
    set_entry(conv, False)
    raw = bdir / "jar-raw"
    rc, out = gradle(["-PjarOut=" + str(raw), "selftestJar"], conv, 600, log, S, reuse=True)
    if rc != 0:
        raise StepFailed("prepare", "the self-test did not compile: " + out[-800:])
    # 2. the same rewriter as for extensions
    rc, out = run_cmd(["java", "-cp", f"{t / 'asm.jar'}:{t / 'asm-commons.jar'}:{t / 'patcher'}", "Patcher", raw, bdir / "jar-patched"], 120, log=log, nice=S.nice)
    if rc != 0:
        raise StepFailed("prepare", "call rewriter failed: " + out[-400:])
    # 3. the module
    set_entry(conv, True, anime)
    js_file, _ = steps.teavm(S, bdir, "selftest", log)
    out = bdir / ("selftest-anime.js" if anime else "selftest.js")
    shutil.copyfile(js_file, out)
    return out


def run(S, log, wasm=None):
    """Returns (list of result lines, wasm path). A result line is 'PASS name' or 'FAIL name: reason'."""
    wasm = wasm or build(S, log)
    p = subprocess.run([str(S.runner_bin()), str(wasm), "--lang", "en", "--cmd", "popular en 1"],
                       capture_output=True, text=True, timeout=600)
    res = json.loads(p.stdout.strip().splitlines()[-1])
    if res.get("stage") != "ok":
        raise StepFailed("module_load", str(res)[:400])
    c = res["commands"][0]
    if c.get("error"):
        raise StepFailed("module_trap", c["error"][:600])
    rows = []
    for line in c["answer"].splitlines()[1:]:       # first line is hasNextPage
        parts = line.split("\t")
        rows.append(parts[1].replace("\\n", " ") if len(parts) > 1 else line)
    return rows, wasm


# ---------------------------------------------------------------- runtime-3 contract (filters, settings)

GOLDEN_FILTERS = [
    {"type": "header", "name": "Filters can be combined"}, {"type": "separator"},
    {"type": "text", "name": "Author", "state": ""},
    {"type": "checkbox", "name": "Safe only", "state": True},
    {"type": "tristate", "name": "Romance", "state": 0},
    {"type": "select", "name": "Status", "values": ["Any", "Ongoing", "Done"], "state": 1},
    {"type": "sort", "name": "Order", "values": ["Title", "Date"], "index": None, "ascending": False},
    {"type": "group", "name": "Genres", "filters": [{"type": "tristate", "name": "Action", "state": 0},
                                                      {"type": "tristate", "name": "Drama", "state": 0}]},
]


def _row(kind, key, title, value, summary="", enabled=True, entries=(), values=()):
    return {"kind": kind, "key": key, "title": title, "summary": summary, "enabled": enabled, "value": value,
            "entries": list(entries), "values": list(values)}


GOLDEN_SETTINGS = [
    _row("group", "", "Images", None),
    _row("switch", "data_saver", "Data saver", False, "Full pictures"),
    _row("list", "quality", "Quality", "hi", "Now: High", entries=["Low", "High"], values=["lo", "hi"]),
    _row("multi", "langs", "Languages", ["en"], "Pick some", entries=["English", "French", "German"], values=["en", "fr", "de"]),
    _row("text", "nick", "Nickname", "holo", "Shown nowhere"),
    _row("switch", "cb", "Check box", True),
    _row("list", "locked", "Refuses changes", "a", entries=["A", "B"], values=["a", "b"]),
    _row("switch", "off", "Switched off", True, enabled=False),
    _row("info", "", "About", None, "Version 1"),
]

DEFAULT_SEARCH = ["query=q", "Author=", "Safe only=true", "Romance=0", "Status=1", "Order=none/-", "Action=0", "Drama=0"]
PREFS_DEFAULT = ["pref data_saver=false", "pref quality=hi", "pref langs=en", "pref nick=holo", "pref locked=a", "pref quality_seen=-"]


def contract(S, wasm):
    """Runs the runtime-3 commands against the self-test module: shapes (holoconv/contract.py) and exact values.
    Returns result lines 'PASS name' or 'FAIL name: reason'."""
    from . import contract as C
    rows = []

    def ok(name, cond, why=""):
        rows.append(("PASS " if cond else "FAIL ") + "contract " + name + ("" if cond else f": {why}"[:500]))

    def titles(answer):
        return [l.split("\t")[1] for l in (answer or "").split("\n")[1:] if l]

    def compact(v):
        return json.dumps(v, ensure_ascii=False, separators=(",", ":"))

    s = C.Session(S.runner_bin(), wasm)
    try:
        a, e = s.ask("version")
        ok("version is 4", (a or "").strip() == "4", f"{a!r} {e}")
        a, e = s.ask("sources")
        f = (a or "").split("\n")[0].split("\t")
        ok("sources line has the settings flag", len(f) == 6 and f[5] == "true", f"{a!r} {e}")
        ok("sources line shape", a is not None and C.validate_sources(a) == [], str(C.validate_sources(a or "")))
        a, e = s.ask("weburl en 175\tA title")
        ok("weburl gives the source's own page address", (a or "").strip() == "url\thttps://selftest.invalid/manga/175", f"{a!r} {e}")
        a, e = s.ask("filters en")
        ok("filters shape", a is not None and C.validate_filters(a) == [], f"{C.validate_filters(a or '')} {e}")
        try:
            got = json.loads(a)
        except Exception:
            got = None
        ok("filters content", got == GOLDEN_FILTERS, f"got {a!r} {e}")
        a2, _ = s.ask("filters en")
        ok("filters the same every time", a2 == a and a is not None)
        # search: defaults when the third field is missing or empty
        for label, cmd in (("no filters field", "search en 1\tq"), ("empty filters field", "search en 1\tq\t")):
            a, e = s.ask(cmd)
            ok("search " + label, a is not None and C.validate_feed(a) == [] and titles(a)[:8] == DEFAULT_SEARCH,
               f"{titles(a)[:8]} {e}")
        # search with every state changed
        ch = json.loads(json.dumps(GOLDEN_FILTERS))
        ch[2]["state"] = 'a"b é'
        ch[3]["state"] = False
        ch[4]["state"] = 2
        ch[5]["state"] = 2
        ch[6]["index"], ch[6]["ascending"] = 1, True
        ch[7]["filters"][0]["state"], ch[7]["filters"][1]["state"] = 1, 2
        a, e = s.ask("search en 2\tq\t" + compact(ch))
        want = ["query=q", 'Author=a"b é', "Safe only=false", "Romance=2", "Status=2", "Order=1/true", "Action=1", "Drama=2"]
        ok("search with filters", a is not None and titles(a)[:8] == want, f"{titles(a)[:8]} {e}")
        # a list that does not fit (fewer entries, a wrong kind at position 0): the text at position 2 still applies, the rest keep their defaults, no crash
        a, e = s.ask("search en 1\tq\t" + compact([{"type": "checkbox", "name": "x", "state": True}, {"type": "separator"}, {"type": "text", "name": "Author", "state": "k"}]))
        t = titles(a)[:8]
        ok("search with a list that does not fit", a is not None and t[2:] == DEFAULT_SEARCH[2:] and t[1] == "Author=k", f"{t} {e}")
        a, e = s.ask("search en 1\tq\tnot json")
        ok("search with broken filters json answers an error", a is None and e, f"{a!r}")
        # settings
        a, e = s.ask("settings en")
        ok("settings shape", a is not None and C.validate_settings(a) == [], f"{C.validate_settings(a or '')} {e}")
        try:
            got = json.loads(a)
        except Exception:
            got = None
        ok("settings content", got == GOLDEN_SETTINGS, f"got {a!r} {e}")

        def settings_now():
            a, _ = s.ask("settings en")
            return {r["key"]: r for r in json.loads(a)} if a else {}

        def prefs_line(name):
            a, _ = s.ask("search en 1\tq\t")
            return [t for t in titles(a) if t.startswith("pref " + name + "=")]

        a, e = s.ask("setsetting en data_saver\ttrue")
        ok("setsetting switch answers OK", a is not None and C.validate_setsetting(a) == [], f"{a!r} {e}")
        r = settings_now().get("data_saver", {})
        ok("setsetting switch is shown and its summary follows", r.get("value") is True and r.get("summary") == "Smaller pictures", str(r))
        ok("the extension's own code reads the new switch value", prefs_line("data_saver") == ["pref data_saver=true"], str(prefs_line("data_saver")))
        s.ask('setsetting en quality\t"lo"')
        r = settings_now().get("quality", {})
        ok("setsetting list: value, %s summary", r.get("value") == "lo" and r.get("summary") == "Now: Low", str(r))
        ok("setsetting list: the extension's change listener ran", prefs_line("quality_seen") == ["pref quality_seen=lo"], str(prefs_line("quality_seen")))
        s.ask('setsetting en langs\t["fr","de"]')
        r = settings_now().get("langs", {})
        ok("setsetting multi", sorted(r.get("value", [])) == ["de", "fr"] and prefs_line("langs") == ["pref langs=de,fr"], f"{r} {prefs_line('langs')}")
        s.ask('setsetting en nick\t"ann \\"x\\" é"')
        r = settings_now().get("nick", {})
        ok("setsetting text with quotes and a non-ASCII letter", r.get("value") == 'ann "x" é' and prefs_line("nick") == ['pref nick=ann "x" é'], f"{r} {prefs_line('nick')}")
        a, e = s.ask('setsetting en locked\t"b"')
        r = settings_now().get("locked", {})
        ok("setsetting refused by the extension's listener: OK, value unchanged", a is not None and r.get("value") == "a", f"{a!r} {e} {r}")
        a, e = s.ask('setsetting en nosuchkey\t"b"')
        ok("setsetting unknown key answers an error", a is None and e, f"{a!r}")
        a, e = s.ask('setsetting en data_saver\t"notabool"')
        ok("setsetting wrong value type answers an error", a is None and e, f"{a!r}")
        ok("settings stay valid after changes", C.validate_settings(s.ask("settings en")[0] or "") == [])
        a, e = s.ask("image en 0\t\thttps://selftest.invalid/scrambled.png")
        ok("image reports interceptor flag", a is not None and C.validate_cover(a) == [] and "intercept\ttrue" in a.splitlines(), f"{a!r} {e}")
        b, eb = s.ask_bytes("image_bytes en 0\t\thttps://selftest.invalid/scrambled.png")
        ok("image_bytes runs interceptor and returns valid PNG bytes", b is not None and b.startswith(b"\x89PNG\r\n\x1a\n") and len(b) > 20, f"{len(b) if b is not None else None} {eb}")
        a, e = s.ask("pages en /lazy")
        ok("pages leaves empty imageUrl without resolving eagerly", a == "0\thttps://selftest.invalid/page0\t\n1\thttps://selftest.invalid/page1\t\n", f"{a!r} {e}")
        a, e = s.ask("image en 1\thttps://selftest.invalid/page1\t")
        ok("image resolves lazy imageUrl on demand (first call)", a is not None and C.validate_cover(a) == [] and a.startswith("url\thttps://selftest.invalid/resolved-1.png\n"), f"{a!r} {e}")
        b, eb = s.ask_bytes("image_bytes en 0\thttps://selftest.invalid/page0\t")
        ok("image_bytes resolves lazy pageUrl and runs interceptor", b is not None and b.startswith(b"\x89PNG\r\n\x1a\n") and len(b) > 20, f"{len(b) if b is not None else None} {eb}")
    finally:
        s.close()
    # a fresh instance sees the saved values only through the module's stored preferences, so a new instance starts at the defaults
    return rows


# ------------------------------------------------------------------------------------------ anime commands

def anime(S, log, wasm=None):
    """Builds the fake anime extension (tests/selftest/AnimeSelfTest.kt) as a module and runs every anime command
    against it, offline. Returns result lines 'PASS name' or 'FAIL name: reason'."""
    from . import contract as C
    wasm = wasm or build(S, log, anime=True)
    rows = []

    def ok(name, cond, why=""):
        rows.append(("PASS " if cond else "FAIL ") + "anime " + name + ("" if cond else f": {why}"[:600]))

    def compact(v):
        return json.dumps(v, ensure_ascii=False, separators=(",", ":"))

    s = C.Session(S.runner_bin(), wasm)
    try:
        a, e = s.ask("version")
        ok("version", (a or "").strip() == "4", f"{a!r} {e}")
        a, e = s.ask("sources")
        want = "2\ten\tanimetest\ttrue\thttps://animetest.invalid\ttrue\tanime\n"
        ok("sources line: seven fields, the seventh is anime, settings true", a == want, f"{a!r} {e}")
        ok("sources shape", C.validate_sources(a or "") == [])
        a, e = s.ask("weburl en /a/1\tOne")
        ok("weburl gives the episode list's page", (a or "").strip() == "url\thttps://animetest.invalid/a/1", f"{a!r} {e}")
        a, e = s.ask("popular en 1")
        ok("popular", a == "hasNextPage\ttrue\n/a/1\tOne\\tTabbed\thttps://animetest.invalid/1.jpg\n/a/2\tTwo\t\n", f"{a!r} {e}")
        def rows_of(page):
            x, err = s.ask(f"popular en {page}")
            return [l.split("\t")[1] for l in (x or "").split("\n")[1:] if l], err
        got, err = rows_of(97)
        ok("local server names (ServerSocket, Socket) load and refuse to listen", got == ["closed=false", "bind refused: a module cannot listen on a port", "closed=true", "socket closed=false"], f"{got} {err}")
        got, err = rows_of(92)
        ok("futures, SSL exception names, stamped lock, curve and permission names, source version, URL.openStream through the client, queues",
           got == ["future false", "future true task done", "future failed: inside", "ssl x", "stamped true", "curve secp256r1", "perm <all permissions>", "names true true true true",
                   "openStream: IOException", "server ctor: IOException", "response 404 Not Found b text/plain", "ua true", "queue a 1 keyset 1"], f"{got} {err}")
        got, err = rows_of(91)
        ok("ICU stand-ins (word breaks, folding, search under a collator) and StringCharacterIterator",
           got == ["words [ab:200][ :0][12:100][,:0]", "norm abc x", "search 1 3 -1 cmp 0", "iter xydone"], f"{got} {err}")
        got, err = rows_of(93)
        ok("key pairs refuse; a thread with a group runs; web view: without the app it asks the person to open the page (a tagged error), with a test double the page's requests reach the client",
           got == ["keys: key pair generation (RSA) is not available in a module", "thread ran",
                   "ls1 null", "ls2 null", "ls3 \"tok\"", "ls4 null", "ls5 null",
                   "webview: HOLO_BROWSER_CHALLENGE \"https://a.invalid/page\"", "challenge url https://a.invalid/page", "again: web view is not available: the app does not provide one for modules yet",
                   "script result {\"len\":4}", "GET https://a.invalid/x.m3u8 main=false ref=https://a.invalid/", "finished https://a.invalid/page#done", "error boom"], f"{got} {err}")
        got, err = rows_of(98)
        ok("web view inline scripts + module export stripping + deferred poll run via js_eval; external Turnstile still asks person",
           got == ["before none", "after \"ok:inline.invalid:Mozilla\"", "turnstile: HOLO_BROWSER_CHALLENGE \"https://turnstile.invalid/@waf/challenge\""], f"{got} {err}")
        got, err = rows_of(94)
        ok("org.json: objects and arrays read, typed getters, optional getters, errors, toString",
           got == ["a=1 s=q\"t c.d=true e=2.5", "b 3 x true 1 dflt", "opt none true false [a, b, c, s]",
                   "{\"a\":1,\"b\":[1,\"x\",null],\"c\":{\"d\":true,\"e\":2.5},\"s\":\"q\\\\\"t\"}", "bad json: JSONException", "missing: No value for nope", "[1,2,[3]]"], f"{got} {err}")
        got, err = rows_of(96)
        ok("UUID.nameUUIDFromBytes (version 3, MD5 of the name)", got == ["5d41402a-bc4b-3a76-b971-9d911017c592"], f"{got} {err}")
        got, err = rows_of(90)
        ok("Rhino VidGuard: host-backed scope, object and JSON result, exit cleanup",
           got == ["object true", "json {\"sig\":42}", "calls 2", "exited true"], f"{got} {err}")
        got, err = rows_of(95)
        ok("QuickJs: host refusal and typed results",
           got == ["refused: host refused", "int 3 Integer", "str abc String", "arr 3 Integer String null", "map 1 Integer", "dbl 1.5 Double",
                   "err boom"], f"{got} {err}")
        a, e = s.ask("popular en 3")
        ok("popular last page has no next", (a or "").startswith("hasNextPage\tfalse\n"), f"{a!r} {e}")
        a, e = s.ask("latest en 2")
        ok("latest", a == "hasNextPage\tfalse\n/a/9\tLatest 2\thttps://animetest.invalid/9.jpg\n", f"{a!r} {e}")
        a, e = s.ask("filters en")
        ok("filters (same shape and content as manga)", a is not None and C.validate_filters(a) == [] and json.loads(a) == GOLDEN_FILTERS, f"{a!r} {e}")
        ch = json.loads(json.dumps(GOLDEN_FILTERS))
        ch[2]["state"], ch[3]["state"], ch[4]["state"], ch[5]["state"] = "x", False, 1, 2
        ch[6]["index"], ch[6]["ascending"] = 0, True
        ch[7]["filters"][1]["state"] = 2
        a, e = s.ask("search en 1\tq\t" + compact(ch))
        got = [l.split("\t")[1] for l in (a or "").split("\n")[1:] if l]
        ok("search with filters", got[:8] == ["query=q", "Author=x", "Safe only=false", "Romance=1", "Status=2", "Order=0/true", "Action=0", "Drama=2"], f"{got} {e}")
        a, e = s.ask("settings en")
        quality_row = {"kind": "list", "key": "preferred_quality", "title": "Preferred quality", "summary": "", "enabled": True, "value": "720p",
                       "entries": ["480p", "720p", "1080p"], "values": ["480p", "720p", "1080p"]}
        ok("settings (same as manga, plus the quality row of this fake)", a is not None and C.validate_settings(a) == [] and json.loads(a) == GOLDEN_SETTINGS + [quality_row], f"{a!r} {e}")
        a, e = s.ask("setsetting en data_saver\ttrue")
        a2, e2 = s.ask("search en 1\tq\t")
        ok("setsetting reaches the extension's own preferences", a is not None and "pref data_saver=true" in (a2 or ""), f"{a!r} {e} {a2!r}")
        a, e = s.ask("details en /a/1")
        want = ("title\tDetails of /a/1\nauthor\tAn Author\nartist\t\nstatus\t2\ngenre\tAction, Drama\nthumbnail\thttps://animetest.invalid/t.jpg\n"
                "description\tLine one\\nLine two\\twith a tab and a back\\\\slash\n")
        ok("details", a == want and C.validate_details(a) == [], f"{a!r} {e}")
        a, e = s.ask("details2 en /a/echo\tAristocrat S3")
        ok("details2 forwards title", a is not None and a.startswith("title\tEcho: Aristocrat S3\n") and C.validate_details(a) == [], f"{a!r} {e}")
        a, e = s.ask("episodes en /a/1")
        want = ("/e/10\tEp 10: the title\t10.0\t0\t\n/e/3\tEp 3: the title\t3.0\t1700000000000\t\n/e/2\tEpisode 2\t2.0\t0\t\n/e/1\tEp 1: the title\t1.0\t0\tGroup\n")
        ok("episodes: newest first, five fields", a == want and C.validate_episodes(a) == [], f"{a!r} {e}")
        a, e = s.ask("episodes2 en /a/echo\tAristocrat S3")
        ok("episodes2 forwards title", a == "/e/1\tTitle: Aristocrat S3\t1.0\t0\t\n" and C.validate_episodes(a) == [], f"{a!r} {e}")
        a, e = s.ask("videos en /e/3")
        ok("videos shape", a is not None and C.validate_videos(a) == [], f"{C.validate_videos(a or '')} {e}")
        servers = json.loads(a) if a else []
        brief = [(x["name"], x["lazy"], [(v["title"], v["url"], v["preferred"], v["headers"], v["subtitles"], v["audio"]) for v in x["videos"]]) for x in servers]
        want = [("Direct", False, [("720p", "https://cdn.test/3/720.mp4", True, {"Referer": "https://animetest.invalid/"}, [{"url": "https://cdn.test/s.vtt", "lang": "en"}], [{"url": "https://cdn.test/a.m4a", "lang": "ja"}]),
                                   ("Auto", "https://cdn.test/3/master.m3u8", False, {}, [], [])]),
                ("Backup", True, []),
                ("Needs resolving", False, [("480p", "", False, {"A": "b"}, [], [])])]
        ok("videos content: direct, lazy and unresolved servers", brief == want, f"{brief}")
        # cover and image answers, one preferred video, the upload date
        a, e = s.ask("cover en https://animetest.invalid/1.jpg")
        lines_ = (a or "").split("\n")
        ok("cover: the request with the source's headers", a is not None and C.validate_cover(a) == [] and lines_[0] == "url\thttps://animetest.invalid/1.jpg"
           and "header\tReferer\thttps://animetest.invalid/" in lines_ and any(l.startswith("header\tUser-Agent\t") for l in lines_), f"{a!r} {e}")
        a, e = s.ask("image en 0\thttps://animetest.invalid/page\thttps://animetest.invalid/img.png")
        ok("image: the picture address (third field) with the source's headers", a is not None and C.validate_cover(a) == [] and (a or "").startswith("url\thttps://animetest.invalid/img.png\n")
           and "header\tReferer\thttps://animetest.invalid/" in (a or "").split("\n"), f"{a!r} {e}")
        a, e = s.ask("videos en /e/5")
        v5 = [(v["title"], v["preferred"]) for x in json.loads(a or "[]") for v in x["videos"]]
        ok("preferred: none marked by the extension, the quality setting picks (default 720p)", a is not None and C.validate_videos(a) == [] and v5 == [("480p", False), ("[SUBBED] 1080p", False), ("720p", True)], f"{v5} {e}")
        a, e = s.ask("videos en /e/6")
        v6 = [(v["title"], v["preferred"]) for x in json.loads(a or "[]") for v in x["videos"]]
        ok("preferred: nothing matches the setting, the extension's own first video", v6 == [("Auto", True), ("Other", False)], f"{v6} {e}")
        a, e = s.ask("setsetting en preferred_quality\t\"1080p\"")
        a, e = s.ask("videos en /e/5")
        v5 = [(v["title"], v["preferred"]) for x in json.loads(a or "[]") for v in x["videos"]]
        ok("preferred: follows a changed quality setting (matches inside '[SUBBED] 1080p')", v5 == [("480p", False), ("[SUBBED] 1080p", True), ("720p", False)], f"{v5} {e}")
        a, e = s.ask("setsetting en preferred_quality\t\"720p\"")
        a, e = s.ask("videos en /e/3")
        v3 = [(v["title"], v["preferred"]) for x in json.loads(a or "[]") for v in x["videos"]]
        ok("preferred: the extension's own mark is kept, nothing else is marked", v3 == [("720p", True), ("Auto", False), ("480p", False)], f"{v3} {e}")
        a, e = s.ask("videos en /e/3")
        lazy_token = servers[1]["token"] if len(servers) > 1 else ""
        raw_token = servers[2]["videos"][0]["token"] if len(servers) > 2 and servers[2]["videos"] else ""
    finally:
        s.close()
    # tokens are all a later command needs: a fresh interpreter (the module was stopped and started again) answers them
    s = C.Session(S.runner_bin(), wasm)
    try:
        a, e = s.ask("hoster en " + lazy_token)
        ok("hoster from a token in a fresh instance", a is not None and C.validate_video_list(a) == [] and
           [(v["title"], v["url"]) for v in json.loads(a)] == [('backup:https://hoster.test/embed/3:data "two":Backup', "https://cdn.test/lazy.mp4")], f"{a!r} {e}")
        a, e = s.ask("resolve en " + raw_token)
        ok("resolve from a token in a fresh instance", a is not None and C.validate_resolved(a) == [] and json.loads(a)["url"] == "https://cdn.test/resolved/7.mp4" and
           json.loads(a)["headers"] == {"A": "b"}, f"{a!r} {e}")
        a, e = s.ask("hoster en v|garbage")
        ok("hoster with a bad token answers an error", a is None and e, f"{a!r}")
        a, e = s.ask("episodes en /nothing")
        ok("another episode list works too", a is not None and a.startswith("/e/10"), f"{a!r} {e}")
    finally:
        s.close()
    return rows, wasm
