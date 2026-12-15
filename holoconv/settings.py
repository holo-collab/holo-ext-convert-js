"""Where things are and how long steps may take. Paths come from settings.json (next to this
folder's parent), then environment variables; nothing is hard-wired."""
import json
import os
import threading
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

DEFAULTS = {
    "work": str(ROOT / "work"),
    "out": str(ROOT / "out"),
    "app_crate": "",         # crates/ext-wasm of the app's source (for the check runner)
    "jobs": 6,
    "teavm_jobs": 0,        # 0 sizes the pool of reusable Gradle JVMs automatically
    "nice": 10,
    "gradle_offline": True,
    # time limits in seconds
    "t_download": 180,
    "t_dex2jar": 120,
    "t_prepare": 180,
    "t_teavm": 900,
    "t_check": 90,
    "t_live": 60,
    "min_free_gb": 60,
}
ENV = {
    "work": "HOLO_WORK", "out": "HOLO_OUT",
    "app_crate": "HOLO_APP_CRATE", "jobs": "HOLO_JOBS",
    "teavm_jobs": "HOLO_TEAVM_JOBS",
}


class Settings(dict):
    @staticmethod
    def cpu_count():
        return len(os.sched_getaffinity(0)) if hasattr(os, "sched_getaffinity") else os.cpu_count() or 1

    def for_batch(self, conversions):
        # Each simultaneous generateJavaScript needs its own Gradle JVM. Queue just that stage.
        conversions = max(1, conversions)
        workers = self.teavm_jobs or max(1, self.cpu_count() // 6)
        batch = Settings(self, teavm_jobs=max(1, min(workers, conversions)))
        batch.teavm_slots = threading.BoundedSemaphore(batch.teavm_jobs)
        return batch

    def __getattr__(self, k):
        try:
            return self[k]
        except KeyError:
            raise AttributeError(k)

    @property
    def work_dir(self):
        return Path(self["work"])

    @property
    def out_dir(self):
        return Path(self["out"])

    @property
    def tools(self):
        return self.work_dir / "tools"

    def runner_bin(self):
        return ROOT / "runner" / "target" / "release" / "holo-check"


def load():
    s = Settings(DEFAULTS)
    f = ROOT / "settings.json"
    if f.exists():
        s.update(json.loads(f.read_text()))
    for k, e in ENV.items():
        if os.environ.get(e):
            s[k] = int(os.environ[e]) if isinstance(DEFAULTS[k], int) else os.environ[e]
    return s
