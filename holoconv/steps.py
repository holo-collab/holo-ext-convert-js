"""The conversion steps. Each raises StepFailed(category, detail) with one of the categories:
download, dex2jar, prepare, missing_stand_in, teavm_error, clang_error, module_load, module_trap, timeout."""
import re
import shutil
import subprocess
import zipfile
from pathlib import Path

from . import axml
from .settings import ROOT
from .util import StepFailed, run, tail

CATEGORIES = ["download", "dex2jar", "prepare", "missing_stand_in", "teavm_error", "clang_error",
              "module_load", "module_trap", "timeout"]


def dex_to_jar(S, apk, jar, log):
    """Android package -> Java classes with dex2jar. The jar also gets the manifest."""
    d2j = S.tools / "dex2jar"
    cp = ":".join(str(p) for p in sorted(d2j.glob("*.jar")))
    rc, out = run(["java", "-cp", cp, "com.googlecode.dex2jar.tools.Dex2jarCmd", "-f", "-o", jar, apk],
                  S.t_dex2jar, log=log, nice=S.nice)
    if rc is None:
        raise StepFailed("timeout", f"dex2jar took more than {S.t_dex2jar} s")
    if rc != 0 or not Path(jar).exists():
        raise StepFailed("dex2jar", tail(out, 6))
    # dex2jar drops non-code entries; keep the manifest and assets/ next to the classes.
    with zipfile.ZipFile(apk) as za, zipfile.ZipFile(jar, "a") as zj:
        existing = set(zj.namelist())
        if "AndroidManifest.xml" not in existing:
            zj.writestr("AndroidManifest.xml", za.read("AndroidManifest.xml"))
        for name in za.namelist():
            if name.startswith("assets/") and not name.endswith("/") and name not in existing:
                zj.writestr(name, za.read(name))


def prepare(S, jar, bdir, log, anime=False):
    """Rewrites unsupported JDK calls in the extension jar and writes the per-extension source files."""
    t = S.tools
    inn = bdir / "jar-in"
    outp = bdir / "jar-patched"
    for d in (inn, outp):
        shutil.rmtree(d, ignore_errors=True)
        d.mkdir(parents=True)
    shutil.copy(jar, inn / "extension.jar")
    rc, out = run(["java", "-cp", f"{t / 'asm.jar'}:{t / 'asm-commons.jar'}:{t / 'patcher'}", "Patcher", inn, outp], S.t_prepare, log=log, nice=S.nice)
    if rc is None:
        raise StepFailed("timeout", f"prepare (call rewriter) took more than {S.t_prepare} s")
    if rc != 0:
        raise StepFailed("prepare", "call rewriter failed: " + tail(out, 5))
    conv = bdir / "conv"
    shutil.rmtree(conv, ignore_errors=True)
    shutil.copytree(ROOT / "shim" / "conv", conv, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin"))
    # entry class from the manifest
    with zipfile.ZipFile(jar) as z:
        names = z.namelist()
        if "AndroidManifest.xml" not in names:
            raise StepFailed("prepare", "the extension has no manifest")
        pkg, classes = axml.package_and_entry(z.read("AndroidManifest.xml"))
        class_files = [n for n in names if n.endswith(".class")]
        # A generic superclass must appear in the class file's Signature constant.
        # Let javap resolve only candidates, including nested and obfuscated classes.
        candidates = [n[:-6].replace("/", ".") for n in class_files
                      if b"Luy/kohesive/injekt/api/FullTypeReference<" in z.read(n)]
    if not classes:
        raise StepFailed("prepare", "the manifest names no extension class")
    if len(classes) > 1:
        raise StepFailed("prepare", f"the manifest names several extension classes: {classes}")
    (conv / "src/main/java/probe/EntryClass.java").write_text(
        "package probe;\n\n/** Written by the converter. */\npublic final class EntryClass {\n"
        f"    public static final boolean ANIME = {'true' if anime else 'false'};\n"
        f"    public static Object create() {{ return new {classes[0]}(); }}\n}}\n")
    # Injekt type table (generic superclass arguments by javap) and resources the extension reads
    rows = []
    for i in range(0, len(candidates), 200):
        p = subprocess.run(["nice", "-n", str(S.nice), "javap", "-cp", str(jar)] + candidates[i:i + 200],
                           capture_output=True, text=True, timeout=S.t_prepare)
        for m in re.finditer(r"class (\S+) extends uy\.kohesive\.injekt\.api\.FullTypeReference<([\w.$]+)>", p.stdout):
            rows.append((m.group(1), m.group(2)))
    lines = ["package probe\n", "// Written by the converter from the extension jar.", "object TypeTable {",
             "    @JvmStatic fun superTypeArgument(c: Class<*>): java.lang.reflect.Type? = when (c.name) {"]
    for c, a in rows:
        lines.append(f'        "{c.replace("$", chr(92) + "$")}" -> {a.replace("$", ".")}::class.java')
    lines += ["        else -> null", "    }", "}", ""]
    (conv / "src/main/kotlin/probe/TypeTable.kt").write_text("\n".join(lines))
    res = [n for n in names if n.startswith("assets/") and not n.endswith("/")]
    (conv / "src/main/resources/probe-resources.txt").write_text("\n".join(res) + "\n")
    return {"entry_class": classes[0], "classes": len(class_files)}


# TeaVM reports what it cannot find as lines like these (see parse_missing).
_RE_CLASS = re.compile(r"(?:Error|error)?:?\s*Class ['`]?([\w.$/<>-]+)['`]? was not found")
_RE_METHOD = re.compile(r"Method ['`]?([\w.$/<>-]+)\(\S* was not found")
_RE_FIELD = re.compile(r"Field ['`]?([\w.$/<>-]+)['`]? was not found")


def parse_missing(text):
    """Classes, methods and fields TeaVM says are missing: {'classes': set, 'methods': set, 'fields': set}."""
    return {
        "classes": {m.group(1).replace("/", ".") for m in _RE_CLASS.finditer(text)},
        "methods": {m.group(1).replace("/", ".") for m in _RE_METHOD.finditer(text)},
        "fields": {m.group(1).replace("/", ".") for m in _RE_FIELD.finditer(text)},
    }


def teavm(S, bdir, name, log):
    """TeaVM: extension + shims -> JavaScript bundle. Returns (js_file, pruned)."""
    jsdir = bdir / "js"
    shutil.rmtree(jsdir, ignore_errors=True)
    pruned = 0
    for attempt in range(4):
        rc, out = _gradle_generate(S, bdir, name, jsdir, log)
        if rc is None or rc == 0:
            break
        lines_ = (bdir / "conv/src/main/kotlin/probe/TypeTable.kt").read_text().split("\n")
        bad = {int(m.group(1)) for m in re.finditer(r"^e: \S*/TypeTable\.kt:(\d+):", out, re.M)}
        others = [l for l in out.splitlines() if l.startswith("e: ") and "/TypeTable.kt:" not in l]
        if not bad or others or not any(lines_[i - 1].startswith('        "') for i in bad if i <= len(lines_)):
            break
        # Rows of the type table that name a class the runtime does not have: drop them and try again.
        f = bdir / "conv/src/main/kotlin/probe/TypeTable.kt"
        lines = f.read_text().split("\n")
        keep = [l for i, l in enumerate(lines, 1) if not (i in bad and l.startswith('        "'))]
        pruned += len(lines) - len(keep)
        f.write_text("\n".join(keep))
    return _teavm_result(S, out, rc, jsdir, pruned)


def _gradle_generate(S, bdir, name, jsdir, log):
    from .setup import gradle
    return gradle([
        "-PusePatched", f"-PextName={name}",
        f"-PsharedLibs={S.tools / 'libs-patched'}", f"-PextLibs={bdir / 'jar-patched'}", f"-PjsOut={jsdir}",
        "generateJavaScript"], bdir / "conv", S.t_teavm, log, S, reuse=True)


def _teavm_result(S, out, rc, jsdir, pruned):
    if rc is None:
        raise StepFailed("timeout", f"TeaVM took more than {S.t_teavm} s")
    js_file = next(jsdir.rglob("extension.js"), None)
    if rc != 0 or js_file is None or not js_file.is_file():
        miss = parse_missing(out)
        if miss["classes"] or miss["methods"] or miss["fields"]:
            raise_missing(miss)
        raise StepFailed("teavm_error", teavm_reason(out), out)
    return js_file, pruned


def teavm_reason(out):
    """The TeaVM or compiler messages of a failed build (not the stack traces or Gradle's own hints)."""
    keep = []
    for l in out.splitlines():
        if l.startswith(("    at ", "caused by", "* ", "> ", "BUILD", "FAILURE", "Note:", "warning:")) or not l.strip():
            continue
        if l.startswith(("Try:", "Run with", "Get more help", "Execution failed")):
            continue
        keep.append(l.strip()[:240])
    return " | ".join(keep[:3]) if keep else tail(out, 6)


def raise_missing(miss):
    items = sorted(miss["classes"]) + sorted(miss["methods"]) + sorted(miss["fields"])
    e = StepFailed("missing_stand_in", "; ".join(items[:12]) + (f" (+{len(items) - 12} more)" if len(items) > 12 else ""))
    e.missing = {k: sorted(v) for k, v in miss.items()}
    raise e
