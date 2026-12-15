"""One-time preparation of the tools the converter needs, under the work folder."""
import os
import shutil
import tempfile
from pathlib import Path

from .settings import ROOT
from .util import StepFailed, download, run, sha256_file

ASM_URL = "https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.8/asm-9.8.jar"
ASM_COMMONS_URL = "https://repo.maven.apache.org/maven2/org/ow2/asm/asm-commons/9.8/asm-commons-9.8.jar"


def gradle(args, cwd, timeout, log, S, extra_env=None, online=False, reuse=False):
    # Keep the compiler JVM warm between extensions, but release its heap after a short idle period.
    options = ["--no-daemon"]
    if reuse:
        if os.environ.get("HOLO_NO_CACHE") == "1":
            options.append("--no-build-cache")
        else:
            options = ["--daemon", "-Dorg.gradle.daemon.idletimeout=120000", "--build-cache"]
    cmd = ["./gradlew", *options, "-q"] + (["--offline"] if S.gradle_offline and not online else []) + args
    return run(cmd, timeout, cwd=cwd, log=log, nice=S.nice, env=extra_env)


def precompile_shim(S, logf):
    """Populate the shared Kotlin cache before parallel conversions start."""
    with tempfile.TemporaryDirectory(dir=S.work_dir) as tmp:
        conv = Path(tmp) / "conv"
        shutil.copytree(ROOT / "shim" / "conv", conv, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin"))
        rc, out = gradle([
            "-PusePatched", f"-PsharedLibs={S.tools / 'libs-patched'}",
            f"-PextLibs={conv / 'empty'}", "compileSharedKotlin",
        ], conv, S.t_teavm, logf, S, online=True, reuse=True)
        if rc != 0:
            raise StepFailed("setup", "could not compile the shared Kotlin shim: " + out[-800:])


def setup(S, log=print):
    t = S.tools
    t.mkdir(parents=True, exist_ok=True)
    logf = S.work_dir / "logs" / "setup.log"
    # ASM + the call-site rewriter
    asm = t / "asm.jar"
    if not asm.exists():
        download(ASM_URL, asm, 120)
    asm_commons = t / "asm-commons.jar"        # class renaming (ClassRemapper) for the rewriter
    if not asm_commons.exists():
        download(ASM_COMMONS_URL, asm_commons, 120)
    pdir = t / "patcher"
    pdir.mkdir(exist_ok=True)
    rc, out = run(["javac", "-cp", f"{asm}:{asm_commons}", "-d", pdir, ROOT / "tools" / "Patcher.java"], 120, log=logf)
    if rc != 0:
        raise StepFailed("setup", "Patcher did not compile: " + out[-300:])
    # libraries shared by every extension (Maven jars, then rewritten once; again when the rewriter changes)
    shared = t / "libs-patched"
    raw = t / "libs-raw"
    stamp = shared / ".patcher-sha256"
    want = sha256_file(ROOT / "tools" / "Patcher.java")
    if not list(raw.glob("*.jar")):
        work = S.work_dir / "setup-conv"
        shutil.rmtree(work, ignore_errors=True)
        shutil.copytree(ROOT / "shim" / "conv", work)
        shutil.rmtree(raw, ignore_errors=True)
        rc, out = gradle(["-PrawLibs=" + str(raw), "exportLibs"], work, 900, logf, S, online=True)
        shutil.rmtree(work, ignore_errors=True)
        if rc != 0:
            raise StepFailed("setup", "could not fetch the library jars: " + out[-400:])
    if not list(shared.glob("*.jar")) or not stamp.exists() or stamp.read_text() != want:
        shutil.rmtree(shared, ignore_errors=True)
        rc, out = run(["java", "-cp", f"{asm}:{asm_commons}:{pdir}", "Patcher", raw, shared], 300, log=logf)
        if rc != 0:
            raise StepFailed("setup", "Patcher failed on the libraries: " + out[-300:])
        stamp.write_text(want)
    log(f"library jars: {len(list(shared.glob('*.jar')))}")
    # dex2jar
    d2j = t / "dex2jar"
    if not list(d2j.glob("dex-tools*.jar")):
        work = S.work_dir / "setup-d2j"
        shutil.rmtree(work, ignore_errors=True)
        shutil.copytree(ROOT / "shim" / "dex2jar", work)
        rc, out = gradle(["-PoutDir=" + str(d2j), "export"], work, 600, logf, S, online=True)
        shutil.rmtree(work, ignore_errors=True)
        if rc != 0:
            raise StepFailed("setup", "could not fetch dex2jar: " + out[-400:])
    log(f"dex2jar: {[p.name for p in d2j.glob('dex-tools*.jar')]}")
    if os.environ.get("HOLO_NO_CACHE") != "1":
        log("precompiling the shared Kotlin shim")
        precompile_shim(S, logf)
