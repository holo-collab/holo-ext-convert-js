"""The state file of one repository run and the files written from it (index, reports)."""
import json
import os
import threading
from collections import Counter, defaultdict
from pathlib import Path


class State:
    def __init__(self, out_repo: Path):
        self.dir = out_repo
        self.file = out_repo / "state.json"
        self.lock = threading.Lock()
        self.data = {"records": {}}
        if self.file.exists():
            self.data = json.loads(self.file.read_text())

    @property
    def records(self):
        return self.data["records"]

    def put(self, rec):
        with self.lock:
            self.records[rec["pkg"]] = rec
            self.dir.mkdir(parents=True, exist_ok=True)
            tmp = self.file.with_suffix(".tmp")
            tmp.write_text(json.dumps(self.data, indent=0))
            os.replace(tmp, self.file)

    def needs_work(self, ext, converter, retry_failed):
        r = self.records.get(ext.pkg)
        if r is None or r["version"] != ext.version or r.get("converter") != converter:
            return True
        if r["status"] == "ok":
            return not (self.dir / r["module"]).exists()
        return retry_failed
