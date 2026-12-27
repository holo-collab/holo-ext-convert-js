import hashlib
import os
import shutil
import signal
import subprocess
import time
import urllib.request
from pathlib import Path


class StepFailed(Exception):
    """A step failed. [category] is the failure category, [detail] the reason in words."""

    def __init__(self, category, detail, log_tail=""):
        super().__init__(f"{category}: {detail}")
        self.category = category
        self.detail = detail
        self.log_tail = log_tail


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def run(cmd, timeout, cwd=None, env=None, log=None, nice=10, input_text=None):
    """Runs [cmd] with a time limit under nice. Returns (returncode or None on timeout, output).
    The whole process group is ended on a timeout (by its pid). Output also goes to [log]."""
    full = (["nice", "-n", str(nice)] if nice else []) + [str(c) for c in cmd]
    e = dict(os.environ)
    if env:
        e.update(env)
    p = subprocess.Popen(full, cwd=cwd, env=e, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                         stdin=subprocess.PIPE if input_text else subprocess.DEVNULL, start_new_session=True)
    try:
        out, _ = p.communicate(input=input_text.encode() if input_text else None, timeout=timeout)
        rc = p.returncode
    except subprocess.TimeoutExpired:
        try:
            os.killpg(p.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        out, _ = p.communicate()
        rc = None
    text = out.decode("utf-8", "replace")
    if log:
        Path(log).parent.mkdir(parents=True, exist_ok=True)
        with open(log, "a") as f:
            f.write(f"$ {' '.join(str(c) for c in cmd)}\n{text}\n[exit {rc}]\n")
    return rc, text


def download(url, dest, timeout):
    """Downloads [url] to [dest] (via a .part file) within [timeout] seconds in total, retrying transient 5xx/network blips."""
    dest = Path(dest)
    dest.parent.mkdir(parents=True, exist_ok=True)
    part = dest.with_name(dest.name + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": "holo-ext-convert-js"})
    t0 = time.time()
    last_ex = None
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=30) as r, open(part, "wb") as f:
                while True:
                    chunk = r.read(1 << 16)
                    if not chunk:
                        break
                    f.write(chunk)
                    if time.time() - t0 > timeout:
                        raise TimeoutError(f"took more than {timeout} s")
            part.replace(dest)
            return
        except Exception as ex:
            part.unlink(missing_ok=True)
            last_ex = ex
            code = getattr(ex, "code", None)
            retryable = (code in (429, 500, 502, 503, 504)) or (code is None and not isinstance(ex, TimeoutError))
            if not retryable or attempt == 3 or (time.time() - t0) > timeout:
                break
            time.sleep(1.5 * (attempt + 1))
    raise StepFailed("download", f"{url}: {last_ex}")


def tail(text, n=25):
    return "\n".join(text.strip().splitlines()[-n:])


def free_gb(path):
    s = os.statvfs(path)
    return s.f_bavail * s.f_frsize / 1e9


def rmtree(p):
    shutil.rmtree(p, ignore_errors=True)
