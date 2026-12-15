"""Converts one extension: download, (dex -> jar), prepare, TeaVM JS, load check."""
import functools
import hashlib
import json
import os
import shutil
import subprocess
import time
from contextlib import nullcontext
from pathlib import Path

from . import steps
from .repos import REPOS, Ext
from .settings import ROOT
from .util import StepFailed, download, rmtree, run, sha256_file

RUNTIME = 4          # optional script evaluation through the app host
BUILD = "jsc"        # TeaVM JavaScript bundle run through QuickJS / Apple JavaScriptCore


def runtime_for_js(data: bytes) -> int:
    """Marks modules calling `holoHost.img` as runtime 5; leaves others at 4."""
    return 5 if b"holoHost.img" in data else RUNTIME


@functools.lru_cache(maxsize=None)
def converter_id():
    """Identifies what decides the module's content: the stand-ins and glue (shim/) and the rewriter (tools/).
    A change here makes --only-changed convert everything again."""
    h = hashlib.sha256()
    files = [p for d in ("shim", "tools") for p in sorted((ROOT / d).rglob("*"))
             if p.is_file() and "__pycache__" not in p.parts and p.suffix not in (".pyc",)]
    for p in files:
        h.update(str(p.relative_to(ROOT)).encode())
        h.update(p.read_bytes())
    return h.hexdigest()[:12]


def tool_versions(S):
    return {
        "teavm": "0.17.1", "kotlin": "2.4.10", "okhttp": "5.4.0",
        "java": "21",
    }


def check_module(S, wasm, live=False, lang=None, log=None):
    """Runs the check runner on a module. Returns its JSON answer (a dict)."""
    exe = S.runner_bin()
    if not exe.exists():
        raise StepFailed("module_load", "the check runner is not built (run setup)")
    cmd = [exe, wasm] + (["--live-popular"] if live else []) + (["--lang", lang] if lang else [])
    rc, out = run(cmd, S.t_live + S.t_check if live else S.t_check, log=log, nice=S.nice)
    if rc is None:
        return {"stage": "timeout", "error": f"the check took more than {S.t_check} s"}
    try:
        return json.loads(out.strip().splitlines()[-1])
    except Exception:
        return {"stage": "crash", "error": f"the check runner ended with {rc}: {out[-300:]}"}


def classify_check(res):
    """Failure (category, detail) of a check result, or None when the module answered version and sources."""
    st = res.get("stage")
    if st == "ok":
        return None
    if st in ("load",):
        return "module_load", res.get("error", "")
    if st in ("version", "sources", "timeout", "crash"):
        return "module_trap", f"{st}: {res.get('error', '')}"
    return "module_trap", str(res)


def input_files(S, ext, ddir, timings, log):
    """Downloads the extension's files; returns (apk path, jar path or None)."""
    ddir.mkdir(parents=True, exist_ok=True)
    t = time.time()
    apk = ddir / f"{ext.pkg}-{ext.version}.apk"
    jar = ddir / f"{ext.pkg}-{ext.version}.jar"
    repo = REPOS[ext.repo]
    if not ext.apk_url:
        raise StepFailed("download", "the index gives no package address")
    if not apk.exists():
        download(ext.apk_url, apk, S.t_download)
    if repo.has_jar and ext.jar_url and not jar.exists():
        download(ext.jar_url, jar, S.t_download)
    timings["download"] = round(time.time() - t, 1)
    return apk, (jar if repo.has_jar and ext.jar_url else None)


def convert_ext(S, ext: Ext, out_repo: Path, keep_build=False):
    """Converts [ext]; writes the module into [out_repo]. Returns the record (a dict)."""
    log = S.work_dir / "logs" / ext.repo / f"{ext.pkg}.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    # Two converter processes can target the same build directory and dex2jar
    # output. Lock the persistent per-package log before clearing either one.
    with log.open("a") as handle:
        if os.name == "posix":
            import fcntl
            fcntl.flock(handle, fcntl.LOCK_EX)
        handle.truncate(0)
        return _convert_ext(S, ext, out_repo, keep_build, log)


def _convert_ext(S, ext, out_repo, keep_build, log):
    t_all = time.time()
    rec = {"pkg": ext.pkg, "name": ext.name, "version": ext.version, "code": ext.code, "repo": ext.repo,
           "status": "failed", "category": None, "detail": None, "seconds": {}, "converter": converter_id()}
    bdir = S.work_dir / "build" / ext.repo / ext.pkg
    timings = rec["seconds"]
    try:
        rmtree(bdir)
        bdir.mkdir(parents=True)
        apk, jar = input_files(S, ext, S.work_dir / "downloads" / ext.repo, timings, log)
        rec["input_sha256"] = sha256_file(apk)
        rec["apk_bytes"] = apk.stat().st_size
        if jar is None:
            t = time.time()
            jar = apk.with_suffix(".jar")     # kept next to the package: small, and the scan reads it
            steps.dex_to_jar(S, apk, jar, log)
            timings["dex2jar"] = round(time.time() - t, 1)
            rec["jar_from"] = "dex2jar"
        else:
            rec["jar_from"] = "repository"
        rec["jar_bytes"] = jar.stat().st_size
        t = time.time()
        info = steps.prepare(S, jar, bdir, log, anime=REPOS[ext.repo].kind == "anime")
        timings["prepare"] = round(time.time() - t, 1)
        rec.update(info)
        t = time.time()
        with getattr(S, "teavm_slots", nullcontext()):
            wait = time.time() - t
            if wait >= 0.1:
                timings["teavm_wait"] = round(wait, 1)
            t = time.time()
            js_file, pruned = steps.teavm(S, bdir, ext.pkg.rsplit(".", 1)[-1], log)
        rec["type_table_rows_dropped"] = pruned
        timings["teavm"] = round(time.time() - t, 1)
        t = time.time()
        res = check_module(S, js_file, log=log)
        timings["check"] = round(time.time() - t, 1)
        bad = classify_check(res)
        if bad:
            raise StepFailed(*bad)
        # Good: keep the module under its list name.
        out_repo.mkdir(parents=True, exist_ok=True)
        name = f"{ext.pkg}-{ext.version}.js"
        part = out_repo / (name + ".part")
        shutil.copyfile(js_file, part)
        os.replace(part, out_repo / name)
        data = (out_repo / name).read_bytes()
        srcs = [{"id": s["id"], "name": s["name"], "lang": s["lang"]} for s in res["sources"]]
        rec["module"] = name
        rec["module_bytes"] = len(data)
        rec["load_ms"] = res.get("ms_since_start")
        rec["sources_match_repository"] = sorted(s["id"] for s in srcs) == sorted(str(s["id"]) for s in ext.sources)
        rec["entry"] = {
            "name": ext.name, "pkg": ext.pkg, "version": ext.version, "code": ext.code, "lang": ext.lang,
            "nsfw": ext.nsfw, "module": name, "sha256": hashlib.sha256(data).hexdigest(), "size": len(data),
            "icon": ext.icon, "runtime": runtime_for_js(data), "build": BUILD, "sources": srcs,
        }
        if REPOS[ext.repo].kind == "anime":
            rec["entry"]["kind"] = "anime"
        rec["status"] = "ok"
    except StepFailed as e:
        rec["category"], rec["detail"] = e.category, e.detail
        if hasattr(e, "missing"):
            rec["missing"] = e.missing
    except Exception as e:  # a bug in the converter must not stop a run
        rec["category"], rec["detail"] = "prepare", f"converter error: {type(e).__name__}: {e}"
    rec["seconds"]["total"] = round(time.time() - t_all, 1)
    if not keep_build:
        rmtree(bdir)
    return rec
