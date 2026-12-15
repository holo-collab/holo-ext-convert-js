"""Format checks for the runtime-3 command answers (the command formats the app reads), and a driver
that runs them against a module through the check runner (the app's own interpreter).

Every validator takes the text a module answered (the body after the first OK line) and returns a list of
problems; an empty list means the answer has the agreed shape."""
import json
import subprocess
import time
from pathlib import Path

FILTER_TYPES = ("header", "separator", "text", "checkbox", "tristate", "select", "sort", "group")
SETTING_KINDS = ("group", "info", "switch", "list", "multi", "text")


def _is_int(v):
    return isinstance(v, int) and not isinstance(v, bool)


def _strs(v):
    return isinstance(v, list) and all(isinstance(x, str) for x in v)


def validate_filter(f, path="filter"):
    if not isinstance(f, dict):
        return [f"{path}: not an object"]
    t = f.get("type")
    if t not in FILTER_TYPES:
        return [f"{path}: unknown type {t!r}"]
    p = []

    def need(key, ok, what):
        if key not in f:
            p.append(f"{path} ({t}): field {key!r} missing")
        elif not ok(f[key]):
            p.append(f"{path} ({t}): field {key!r} is not {what}: {f[key]!r}")
    if t != "separator":
        need("name", lambda v: isinstance(v, str), "a string")
    if t == "text":
        need("state", lambda v: isinstance(v, str), "a string")
    elif t == "checkbox":
        need("state", lambda v: isinstance(v, bool), "true or false")
    elif t == "tristate":
        need("state", lambda v: _is_int(v) and v in (0, 1, 2), "0, 1 or 2")
    elif t == "select":
        need("values", _strs, "a list of strings")
        need("state", _is_int, "an index")
        if _strs(f.get("values")) and _is_int(f.get("state")) and f["values"] and not 0 <= f["state"] < len(f["values"]):
            p.append(f"{path} (select): state {f['state']} outside the {len(f['values'])} values")
    elif t == "sort":
        need("values", _strs, "a list of strings")
        need("index", lambda v: v is None or _is_int(v), "an index or null")
        need("ascending", lambda v: isinstance(v, bool), "true or false")
        if _strs(f.get("values")) and _is_int(f.get("index")) and not 0 <= f["index"] < len(f["values"]):
            p.append(f"{path} (sort): index {f['index']} outside the {len(f['values'])} values")
    elif t == "group":
        need("filters", lambda v: isinstance(v, list), "a list")
        if isinstance(f.get("filters"), list):
            for i, c in enumerate(f["filters"]):
                p += validate_filter(c, f"{path}.filters[{i}]")
    return p


def validate_filters(text):
    """`filters <lang>` answer: ONE line holding a JSON array of filter objects."""
    body = text.strip("\n")
    if "\n" in body:
        return ["the answer is more than one line"]
    try:
        arr = json.loads(body)
    except Exception as e:
        return [f"not JSON: {e}"]
    if not isinstance(arr, list):
        return ["not a JSON array"]
    p = []
    for i, f in enumerate(arr):
        p += validate_filter(f, f"filters[{i}]")
    return p


def validate_setting(r, path="row"):
    if not isinstance(r, dict):
        return [f"{path}: not an object"]
    k = r.get("kind")
    if k not in SETTING_KINDS:
        return [f"{path}: unknown kind {k!r}"]
    p = []
    for key, ok, what in (("key", lambda v: isinstance(v, str), "a string"), ("title", lambda v: isinstance(v, str), "a string"),
                          ("summary", lambda v: isinstance(v, str), "a string"), ("enabled", lambda v: isinstance(v, bool), "true or false")):
        if key not in r:
            p.append(f"{path} ({k}): field {key!r} missing")
        elif not ok(r[key]):
            p.append(f"{path} ({k}): field {key!r} is not {what}: {r[key]!r}")
    v = r.get("value")
    if k == "switch" and not isinstance(v, bool):
        p.append(f"{path} (switch): value must be true or false: {v!r}")
    if k == "text" and not isinstance(v, str):
        p.append(f"{path} (text): value must be a string: {v!r}")
    if k == "multi" and not _strs(v):
        p.append(f"{path} (multi): value must be a list of strings: {v!r}")
    if k == "list" and not isinstance(v, str):
        p.append(f"{path} (list): value must be a string: {v!r}")
    if k in ("list", "multi"):
        e, vals = r.get("entries"), r.get("values")
        if not _strs(e) or not _strs(vals):
            p.append(f"{path} ({k}): entries and values must be lists of strings")
        elif len(e) != len(vals):
            p.append(f"{path} ({k}): {len(e)} entries but {len(vals)} values")
        else:
            # a list the extension fills from the network (entries still empty) can hold a value of its own
            if k == "list" and isinstance(v, str) and v != "" and vals and v not in vals:
                p.append(f"{path} (list): value {v!r} is not one of the values")
            if k == "multi" and _strs(v):
                p += [f"{path} (multi): value {x!r} is not one of the values" for x in v if vals and x not in vals]
    if k in ("group", "info") and v is not None:
        p.append(f"{path} ({k}): value must be null")
    return p


def validate_settings(text):
    """`settings <lang>` answer: ONE line holding a JSON array of rows."""
    body = text.strip("\n")
    if "\n" in body:
        return ["the answer is more than one line"]
    try:
        arr = json.loads(body)
    except Exception as e:
        return [f"not JSON: {e}"]
    if not isinstance(arr, list):
        return ["not a JSON array"]
    p = []
    keys = set()
    for i, r in enumerate(arr):
        p += validate_setting(r, f"settings[{i}]")
        if isinstance(r, dict) and r.get("kind") not in ("group", "info") and r.get("key") in keys:
            p.append(f"settings[{i}]: key {r.get('key')!r} appears twice")
        if isinstance(r, dict):
            keys.add(r.get("key"))
    return p


def validate_feed(text):
    """`popular`, `latest`, `search`: hasNextPage line, then url<TAB>title<TAB>thumbnail lines."""
    lines = text.split("\n")
    if lines and lines[-1] == "":
        lines.pop()
    if not lines or lines[0] not in ("hasNextPage\ttrue", "hasNextPage\tfalse"):
        return [f"first line is not hasNextPage<TAB>true|false: {lines[0][:60] if lines else ''!r}"]
    return [f"line {i + 2}: {len(l.split(chr(9)))} fields, want 3" for i, l in enumerate(lines[1:]) if len(l.split("\t")) != 3]


def validate_sources(text):
    """`sources`: id<TAB>lang<TAB>name<TAB>latest<TAB>site[<TAB>settings[<TAB>anime]]."""
    lines = [l for l in text.split("\n") if l]
    if not lines:
        return ["no sources"]
    p = []
    for i, l in enumerate(lines):
        f = l.split("\t")
        if not 5 <= len(f) <= 7:
            p.append(f"line {i + 1}: {len(f)} fields, want 5 to 7")
            continue
        if not f[0].lstrip("-").isdigit():
            p.append(f"line {i + 1}: id is not a number")
        if f[3] not in ("true", "false"):
            p.append(f"line {i + 1}: latest is not true|false")
        if len(f) > 5 and f[5] not in ("true", "false", ""):
            p.append(f"line {i + 1}: settings flag is not true|false")
        if len(f) > 6 and f[6] not in ("anime", ""):
            p.append(f"line {i + 1}: seventh field is not 'anime'")
    return p


def validate_setsetting(text):
    """`setsetting` answer: OK, nothing more needed (the body may be empty)."""
    return [] if text.strip() == "" else [f"unexpected body: {text[:80]!r}"]


# ------------------------------------------------------------------------------ anime commands

def validate_details(text):
    """`details`: key<TAB>value lines: title, author, artist, status (0 to 6), genre, thumbnail, description."""
    want = ["title", "author", "artist", "status", "genre", "thumbnail", "description"]
    rows = [l.split("\t", 1) for l in text.split("\n") if l]
    p = []
    keys = [r[0] for r in rows]
    for k in want:
        if k not in keys:
            p.append(f"line for {k!r} missing")
    for r in rows:
        if len(r) != 2:
            p.append(f"line without a tab: {r[0][:40]!r}")
        elif r[0] == "status" and not (r[1].isdigit() and 0 <= int(r[1]) <= 6):
            p.append(f"status is not 0 to 6: {r[1]!r}")
    return p


def validate_episodes(text):
    """`episodes`: url<TAB>name<TAB>number<TAB>date<TAB>scanlator, newest first."""
    p = []
    for i, l in enumerate(x for x in text.split("\n") if x):
        f = l.split("\t")
        if len(f) != 5:
            p.append(f"line {i + 1}: {len(f)} fields, want 5")
            continue
        try:
            float(f[2])
        except ValueError:
            p.append(f"line {i + 1}: number is not a decimal: {f[2]!r}")
        if not f[3].isdigit():
            p.append(f"line {i + 1}: date is not milliseconds (digits): {f[3]!r}")
        if not f[0]:
            p.append(f"line {i + 1}: empty url")
    return p


def host_call_needed(error):
    """Names the host call an extension asked for that the app does not offer yet (the stand-ins say so in their error text)."""
    if not error:
        return None
    if "js_eval is not available" in error:
        return "js_eval"
    if "HOLO_BROWSER_CHALLENGE" in error:
        return "browser check (the person opens the site's page)"
    if "web view is not available" in error:
        return "webview"
    return None


def validate_pages(text):
    """`pages`: index<TAB>url<TAB>image_url lines (at least one)."""
    lines = [l for l in text.split("\n") if l]
    if not lines:
        return ["no pages"]
    p = []
    for i, l in enumerate(lines):
        f = l.split("\t")
        if len(f) != 3:
            p.append(f"line {i + 1}: {len(f)} fields, want 3")
        elif not f[0].isdigit():
            p.append(f"line {i + 1}: index is not a number: {f[0]!r}")
        elif not (f[1] or f[2]):
            p.append(f"line {i + 1}: neither a page address nor a picture address")
    return p


def validate_cover(text):
    """`cover` / `image`: `url<TAB>address`, then `header<TAB>name<TAB>value` (or `intercept<TAB>true`) lines."""
    lines = [l for l in text.split("\n") if l]
    if not lines:
        return ["empty answer"]
    p = []
    f = lines[0].split("\t")
    if len(f) != 2 or f[0] != "url" or not f[1].startswith(("http://", "https://")):
        p.append(f"first line is not url<TAB>http(s) address: {lines[0][:80]!r}")
    for i, l in enumerate(lines[1:], 2):
        f = l.split("\t")
        if f == ["intercept", "true"]:
            continue
        if len(f) != 3 or f[0] != "header" or not f[1]:
            p.append(f"line {i}: not header<TAB>name<TAB>value: {l[:60]!r}")
    return p


def _no_repeated_names(h, path):
    seen = {}
    for k in h:
        if k.lower() in seen:
            return [f"{path}: header {k!r} repeats {seen[k.lower()]!r} (names are not case sensitive)"]
        seen[k.lower()] = k
    return []


def validate_video(v, path="video"):
    if not isinstance(v, dict):
        return [f"{path}: not an object"]
    p = []
    for key, ok, what in (("token", lambda x: isinstance(x, str) and x != "", "a non-empty string"), ("title", lambda x: isinstance(x, str), "a string"),
                          ("url", lambda x: isinstance(x, str), "a string"), ("preferred", lambda x: isinstance(x, bool), "true or false")):
        if key not in v:
            p.append(f"{path}: field {key!r} missing")
        elif not ok(v[key]):
            p.append(f"{path}: field {key!r} is not {what}: {v[key]!r}")
    if isinstance(v.get("url"), str) and v["url"] and not v["url"].startswith(("http://", "https://")):
        p.append(f"{path}: url is not an http(s) address: {v['url'][:60]!r}")
    h = v.get("headers", {})
    if not isinstance(h, dict) or not all(isinstance(a, str) and isinstance(b, str) for a, b in h.items()):
        p.append(f"{path}: headers must be an object of strings")
    elif isinstance(h, dict):
        p += _no_repeated_names(h, path)
    for key in ("subtitles", "audio"):
        t = v.get(key, [])
        if not isinstance(t, list) or not all(isinstance(x, dict) and isinstance(x.get("url"), str) and isinstance(x.get("lang"), str) for x in t):
            p.append(f"{path}: {key} must be a list of {{url, lang}}")
    if "token" in v and isinstance(v["token"], str) and v["token"].startswith("s") and v["token"][1:2].isdigit() and "|" in v["token"]:
        p.append(f"{path}: the token starts with the app's own s<digit>| prefix")
    return p


def _json_line(text):
    body = text.strip("\n")
    if "\n" in body:
        return None, ["the answer is more than one line"]
    try:
        return json.loads(body), []
    except Exception as e:
        return None, [f"not JSON: {e}"]


def validate_videos(text):
    """`videos`: ONE line, a JSON array of servers {name, token, lazy, videos:[VIDEO]}."""
    arr, p = _json_line(text)
    if p:
        return p
    if not isinstance(arr, list):
        return ["not a JSON array"]
    for i, s in enumerate(arr):
        if not isinstance(s, dict):
            p.append(f"servers[{i}]: not an object")
            continue
        for key, ok, what in (("name", lambda x: isinstance(x, str), "a string"), ("token", lambda x: isinstance(x, str) and x != "", "a non-empty string"),
                              ("lazy", lambda x: isinstance(x, bool), "true or false"), ("videos", lambda x: isinstance(x, list), "a list")):
            if key not in s:
                p.append(f"servers[{i}]: field {key!r} missing")
            elif not ok(s[key]):
                p.append(f"servers[{i}]: field {key!r} is not {what}")
        if s.get("lazy") is True and s.get("videos"):
            p.append(f"servers[{i}]: a lazy server must give no videos yet")
        for j, v in enumerate(s.get("videos") or []):
            p += validate_video(v, f"servers[{i}].videos[{j}]")
    every = [v for s in arr if isinstance(s, dict) for v in (s.get("videos") or []) if isinstance(v, dict)]
    if every and not any(v.get("preferred") is True for v in every):
        p.append("videos are listed but none is marked preferred")
    return p


def validate_video_list(text):
    """`hoster`: ONE line, a JSON array of VIDEO."""
    arr, p = _json_line(text)
    if p:
        return p
    if not isinstance(arr, list):
        return ["not a JSON array"]
    for j, v in enumerate(arr):
        p += validate_video(v, f"videos[{j}]")
    if arr and not any(isinstance(v, dict) and v.get("preferred") is True for v in arr):
        p.append("videos are listed but none is marked preferred")
    return p


def validate_resolved(text):
    """`resolve`: ONE line, one VIDEO object with the address filled in."""
    o, p = _json_line(text)
    if p:
        return p
    p = validate_video(o, "video")
    if isinstance(o, dict) and not o.get("url"):
        p.append("video: url is still empty after resolve")
    return p


# ---------------------------------------------------------------------------------------------- driver

class Session:
    """One module, one interpreter instance, commands one after the other (the check runner's --stdin mode)."""

    def __init__(self, runner, module, live=False, timeout=90):
        args = [str(runner), str(module), "--stdin"] + (["--live"] if live else [])
        self.p = subprocess.Popen(args, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        self.timeout = timeout
        self.live = live
        self.retries = 0
        self.head = json.loads(self.p.stdout.readline())
        self.log = []

    def ask(self, cmd):
        """Returns (answer text or None, error text or None). With the network on, one "network error" answer (the
        host's own connection failure, seen now and then on the first call of a process) is asked once more after 3 s;
        the retry is counted in self.retries."""
        rec = self._send(cmd)
        return rec.get("answer"), rec.get("error")

    def ask_bytes(self, cmd):
        """Like ask(), but decodes raw binary bytes from answer_hex when present."""
        rec = self._send(cmd)
        hx = rec.get("answer_hex")
        return (bytes.fromhex(hx) if hx is not None else None), rec.get("error")

    def _send(self, cmd):
        assert "\n" not in cmd
        for attempt in (0, 1):
            self.p.stdin.write(cmd + "\n")
            self.p.stdin.flush()
            rec = json.loads(self.p.stdout.readline())
            self.log.append(rec)
            if attempt == 0 and self.live and rec.get("error") and "network error" in rec["error"] and "offline check" not in rec["error"]:
                self.retries += 1
                time.sleep(3)
                continue
            break
        return rec

    def close(self):
        try:
            self.p.stdin.close()
            self.p.wait(timeout=10)
        except Exception:
            self.p.kill()


def mutate_filters(filters, limit=2):
    """A copy of the filter array with up to [limit] filters (searching groups too) set to a non-default state:
    first a tri-state to include, a select to its last value, a sort to its last value, a check box flipped; a
    text box only when nothing else can change. Returns (copy, description or None)."""
    import copy
    arr = copy.deepcopy(filters)
    flat = []

    def walk(items):
        for f in items:
            if f.get("type") == "group":
                walk(f["filters"])
            else:
                flat.append(f)
    walk(arr)
    done = []
    for kind in ("tristate", "select", "sort", "checkbox", "text"):
        if len(done) >= limit or (kind == "text" and done):
            break
        for f in flat:
            if f.get("type") != kind:
                continue
            if kind == "tristate":
                f["state"] = 1
                done.append(f"tristate {f['name']} -> include")
            elif kind == "select" and len(f["values"]) > 1:
                f["state"] = len(f["values"]) - 1 if f["state"] != len(f["values"]) - 1 else 0
                done.append(f"select {f['name']} -> {f['values'][f['state']]}")
            elif kind == "sort" and f["values"]:
                f["index"], f["ascending"] = len(f["values"]) - 1, True
                done.append(f"sort {f['name']} -> {f['values'][-1]}")
            elif kind == "checkbox":
                f["state"] = not f["state"]
                done.append(f"checkbox {f['name']} -> {f['state']}")
            elif kind == "text":
                f["state"] = "holo"
                done.append(f"text {f['name']} -> holo")
            else:
                continue
            break
    return arr, "; ".join(done) or None


def new_value(row):
    """A value different from the row's, in the shape `setsetting` takes; None when the row cannot be set."""
    k, v = row["kind"], row.get("value")
    if k == "switch":
        return not v
    if k == "text":
        return (v or "") + "x"
    if k == "list":
        other = [x for x in row["values"] if x != v]
        return other[0] if other else None
    if k == "multi":
        if not row["values"]:
            return None
        first = row["values"][0]
        return [x for x in v if x != first] if first in v else list(v) + [first]
    return None


def _reached_network(error):
    """In the offline run a search stops at its first network call; that call (and its address, which shows what
    the module made of the filters) is as far as the module can be checked without the network."""
    return bool(error) and ("offline check: refused" in error or "network error" in error)


def contract_run(runner, module, lang, live=False, search_query="a"):
    """Runs every runtime-3 command once against a module and checks the shapes. Returns a dict:
    results (name -> {ok, problems, note}), plus raw details. Settings are applied to a fresh interpreter
    instance, whose preferences are thrown away afterwards."""
    s = Session(runner, module, live=live)
    res = {}

    def rec(name, problems, note=""):
        res[name] = {"ok": not problems, "problems": problems, "note": note}

    try:
        a, e = s.ask("version")
        ver = int(a.strip()) if a and a.strip().isdigit() else None
        rec("version", [] if ver is not None and ver >= 3 else [f"version answer {a!r} {e or ''}"[:200]], f"version {ver}")
        a, e = s.ask("sources")
        rec("sources", validate_sources(a) if a is not None else [f"error: {e}"[:300]])
        has_settings_flag = None
        if a:
            for l in a.split("\n"):
                f = l.split("\t")
                if len(f) > 1 and f[1] == lang:
                    has_settings_flag = len(f) > 5 and f[5] == "true"
        a, e = s.ask(f"filters {lang}")
        fl = None
        if a is None:
            rec("filters", [f"error: {e}"[:300]])
        else:
            pr = validate_filters(a)
            rec("filters", pr)
            if not pr:
                fl = json.loads(a.strip())
                a2, _ = s.ask(f"filters {lang}")
                rec("filters_same_every_time", [] if a2 == a else ["a second ask gave a different list"])
        if fl is not None:
            a, e = s.ask(f"search {lang} 1\t{search_query}\t")
            if a is None and not live and _reached_network(e):
                rec("search_without_filters", [], "offline: reached the network call: " + e[:160])
            else:
                rec("search_without_filters", validate_feed(a) if a is not None else [f"error: {e}"[:300]],
                    f"{max(0, len((a or '').split(chr(10))) - 2)} titles" if a else "")
            mut, what = mutate_filters(fl)
            if what:
                a, e = s.ask(f"search {lang} 1\t{search_query}\t{json.dumps(mut, ensure_ascii=False, separators=(',', ':'))}")
                if a is None and not live and _reached_network(e):
                    rec("search_with_filters", [], f"{what}; offline: reached the network call: " + e[:200])
                else:
                    rec("search_with_filters", validate_feed(a) if a is not None else [f"error: {e}"[:300]],
                        f"{what}; {max(0, len((a or '').split(chr(10))) - 2)} titles" if a else what)
            else:
                res["search_with_filters"] = {"ok": True, "problems": [], "note": "no changeable filter to set"}
        a, e = s.ask(f"cover {lang} https://cover.invalid/c.jpg")
        rec("cover", validate_cover(a) if a is not None else [f"error: {e}"[:300]], "")
        a, e = s.ask(f"settings {lang}")
        rows = None
        if a is None:
            rec("settings", [f"error: {e}"[:300]])
        else:
            pr = validate_settings(a)
            rec("settings", pr, f"{len(json.loads(a)) if not pr else '?'} rows; sources flag {has_settings_flag}")
            if not pr:
                rows = json.loads(a.strip())
                if rows and has_settings_flag is False:
                    res["settings"]["ok"] = False
                    res["settings"]["problems"].append("rows exist but the sources line says settings=false")
        if rows is not None:
            applied, refused, errors = [], [], []
            for r in rows:
                nv = new_value(r) if r["kind"] in ("switch", "list", "multi", "text") else None
                if nv is None:
                    continue
                a, e = s.ask(f"setsetting {lang} {r['key']}\t{json.dumps(nv, ensure_ascii=False, separators=(',', ':'))}")
                if a is None:
                    errors.append(f"{r['key']}: {e}"[:200])
                    continue
                bad = validate_setsetting(a)
                if bad:
                    errors.append(f"{r['key']}: {bad[0]}")
                    continue
                a, e = s.ask(f"settings {lang}")
                again = {x["key"]: x for x in json.loads(a.strip())} if a else {}
                got = again.get(r["key"], {}).get("value")
                (applied if got == nv else refused).append(r["key"])
            rec("setsetting", errors, f"{len(applied)} applied, {len(refused)} not applied (the extension's own listener may say no): {refused[:5]}")
    finally:
        s.close()
    if s.retries:
        res["_retries"] = {"ok": True, "problems": [], "note": f"{s.retries} call(s) repeated once after a network error"}
    return res


def manga_chain(runner, module, lang, query="a"):
    """The manga chain against a module, with the network: popular, one search, details of the first title, its chapter
    list, the page list of its first (oldest-listed) chapter. A handful of requests; nothing is downloaded beyond the
    answers. Returns a dict name -> {ok, problems, note}."""
    s = Session(runner, module, live=True)
    res = {}

    def rec(name, problems, note=""):
        res[name] = {"ok": not problems, "problems": problems, "note": note}

    def ask(cmd, check, name, note=lambda a: ""):
        a, e = s.ask(cmd)
        if a is None:
            rec(name, [f"error: {e}"[:300]])
            return None
        pr = check(a)
        rec(name, pr, note(a) if not pr else "")
        return a if not pr else None
    try:
        a = ask(f"popular {lang} 1", validate_feed, "popular", lambda a: f"{len(a.splitlines()) - 1} titles")
        if not a:
            return res
        titles = [l.split("\t") for l in a.split("\n")[1:] if l]
        if not titles:
            rec("popular", ["no titles"])
            return res
        ask(f"search {lang} 1\t{query}\t", validate_feed, "search", lambda a: f"{len(a.splitlines()) - 1} titles")
        t = titles[0]
        ask(f"details {lang} {t[0]}", validate_details, "details", lambda a: "title " + a.split("\n")[0][6:60])
        a = ask(f"chapters {lang} {t[0]}", validate_episodes, "chapters", lambda a: f"{len([x for x in a.split(chr(10)) if x])} chapters")
        if not a:
            return res
        ch = [l.split("\t") for l in a.split("\n") if l][0]
        ask(f"pages {lang} {ch[0]}", validate_pages, "pages", lambda a: f"{len([x for x in a.split(chr(10)) if x])} pages")
    finally:
        s.close()
    return res


def probe_media(url, headers, timeout=20):
    """One request for a video address with the headers the module gave: does it answer with something playable? A file is
    asked for its first bytes only (Range); a playlist is read (it is small). Returns {playable, kind, status, type, note}."""
    import urllib.request
    h = {k: v for k, v in (headers or {}).items()}
    is_hls = ".m3u8" in url.split("?")[0].lower()
    if not is_hls and not any(k.lower() == "range" for k in h):
        h["Range"] = "bytes=0-1023"
    out = {"playable": False, "kind": "hls" if is_hls else "file", "status": None, "type": "", "note": ""}
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=timeout) as r:
            out["status"] = r.status
            out["type"] = r.headers.get("Content-Type", "")
            head = r.read(2048 if not is_hls else 65536)
    except Exception as e:
        out["note"] = f"{type(e).__name__}: {e}"[:160]
        return out
    t = out["type"].lower()
    if head.lstrip().startswith(b"#EXTM3U"):
        out["kind"], out["playable"] = "hls", True
    elif t.startswith(("video/", "audio/")) or "mpegurl" in t or "octet-stream" in t and head[4:8] in (b"ftyp", b"moov", b"free", b"mdat") or head[4:8] == b"ftyp" or head[:4] in (b"\x1aE\xdf\xa3", b"OggS") or head[:3] == b"ID3":
        out["playable"] = True
    elif t.startswith(("text/html", "application/json", "text/plain")):
        out["note"] = "the address answered with a page, not a media file"
    else:
        out["note"] = "unrecognised answer"
    return out


def anime_run(runner, module, lang, live=False, episode_index=0, media=False):
    """The anime chain against a module: sources, popular, details, episodes, videos (and hoster / resolve when the
    answer needs them). Needs the network for everything after `sources`; stops at the list of video addresses.
    Returns a dict name -> {ok, problems, note}."""
    s = Session(runner, module, live=live)
    res = {}
    info = {}

    def rec(name, problems, note=""):
        res[name] = {"ok": not problems, "problems": problems, "note": note}

    def ask(cmd, check, name, note=lambda a: ""):
        a, e = s.ask(cmd)
        if a is None:
            need = host_call_needed(e)
            rec(name, [f"NEEDS host call {need}: {e}"[:400] if need else f"error: {e}"[:400]])
            if need:
                info.setdefault("needs", []).append(need)
            return None
        pr = check(a)
        rec(name, pr, note(a) if not pr else "")
        return a if not pr else None
    try:
        a, e = s.ask("version")
        rec("version", [] if (a or "").strip().isdigit() and int(a) >= 3 else [f"{a!r} {e}"[:200]])
        a, e = s.ask("sources")
        pr = validate_sources(a) if a is not None else [f"error: {e}"[:300]]
        if not pr and not any(len(l.split("\t")) == 7 and l.split("\t")[6] == "anime" for l in a.split("\n") if l):
            pr.append("no source line has anime as its seventh field")
        rec("sources", pr, a.split("\n")[0][:120] if a else "")
        a = ask(f"filters {lang}", validate_filters, "filters")
        a = ask(f"settings {lang}", validate_settings, "settings")
        ask(f"cover {lang} https://cover.invalid/c.jpg", validate_cover, "cover")
        if not live:
            # offline, a search stops at its first network call; that refused call is as far as the module can be checked
            a, e = s.ask(f"search {lang} 1\ta\t")
            if a is None and _reached_network(e):
                rec("search_without_filters", [], "offline: reached the network call: " + (e or "")[:120])
            elif a is None:
                need = host_call_needed(e)
                rec("search_without_filters", [f"NEEDS host call {need}: {e}"[:300] if need else f"error: {e}"[:300]])
            else:
                rec("search_without_filters", validate_feed(a))
            return res
        a = ask(f"popular {lang} 1", validate_feed, "popular", lambda a: f"{len(a.splitlines()) - 1} titles")
        if not a:
            return res
        first = a.split("\n")[1].split("\t")
        info["anime"] = first[0]
        a = ask(f"details {lang} {first[0]}", validate_details, "details", lambda a: "title " + a.split("\n")[0][6:70])
        a = ask(f"episodes {lang} {first[0]}", validate_episodes, "episodes", lambda a: f"{len([x for x in a.split(chr(10)) if x])} episodes")
        if not a:
            return res
        eps = [l.split("\t") for l in a.split("\n") if l]
        ep = eps[min(episode_index, len(eps) - 1)]
        info["episode"] = ep[0]
        a = ask(f"videos {lang} {ep[0]}", validate_videos, "videos", lambda a: f"{len(json.loads(a))} servers, {sum(len(x['videos']) for x in json.loads(a))} videos listed")
        if not a:
            return res
        servers = json.loads(a)
        lazy = [x for x in servers if x["lazy"]]
        direct = [v for x in servers for v in x["videos"]]
        if lazy and not direct:
            b = ask(f"hoster {lang} {lazy[0]['token']}", validate_video_list, "hoster", lambda b: f"{len(json.loads(b))} videos from server {lazy[0]['name']!r}")
            direct = json.loads(b) if b else []
        need = [v for v in direct if not v["url"]]
        if need and not any(v["url"] for v in direct):
            ask(f"resolve {lang} {need[0]['token']}", validate_resolved, "resolve", lambda c: "resolved one video")
        elif direct:
            rec("video_addresses", [] if any(v["url"] for v in direct) else ["no video has an address"],
                "; ".join(f"{v['title']} {v['url'][:70]}" for v in direct[:3] if v["url"]))
        info["videos"] = [{"title": v["title"], "url": v["url"][:100]} for v in direct[:5]]
        if media:
            pick = next((v for v in direct if v["preferred"] and v["url"]), None) or next((v for v in direct if v["url"]), None)
            if pick is None:
                rec("media", ["no video with an address to ask"])
            else:
                m = probe_media(pick["url"], pick["headers"])
                rec("media", [] if m["playable"] else [f"not playable: status {m['status']} type {m['type']!r} {m['note']}"],
                    f"{m['kind']} {m['status']} {m['type']}")
    finally:
        s.close()
    res["_info"] = {"ok": True, "problems": [], "note": json.dumps(info)[:600]}
    return res
