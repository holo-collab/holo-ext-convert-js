import os
import sys
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))

from holoconv import settings, setup


class GradleBatchTest(unittest.TestCase):
    def test_cache_switch_controls_gradle_cache(self):
        s = settings.Settings(settings.DEFAULTS)
        for disabled in ("0", "1"):
            with self.subTest(disabled=disabled), mock.patch.dict(os.environ, {"HOLO_NO_CACHE": disabled}):
                with mock.patch.object(setup, "run") as run:
                    setup.gradle(["generateJavaScript"], ROOT, 30, None, s, reuse=True)
                    cmd = run.call_args.args[0]
                    self.assertIn("--no-build-cache" if disabled == "1" else "--build-cache", cmd)
                    self.assertIn("--no-daemon" if disabled == "1" else "--daemon", cmd)

    def test_batch_reuses_a_limited_number_of_teavm_workers(self):
        s = settings.Settings(settings.DEFAULTS)
        with mock.patch.object(s, "cpu_count", return_value=12):
            batch = s.for_batch(4)
            self.assertEqual(batch.teavm_jobs, 2)
            with batch.teavm_slots, batch.teavm_slots:
                self.assertFalse(batch.teavm_slots.acquire(blocking=False))
            self.assertEqual(s.for_batch(1).teavm_jobs, 1)
            s["teavm_jobs"] = 3
            self.assertEqual(s.for_batch(4).teavm_jobs, 3)


if __name__ == "__main__":
    unittest.main()
