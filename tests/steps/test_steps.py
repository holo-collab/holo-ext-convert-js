"""Tests for holoconv.steps APK entry preservation (AndroidManifest.xml and assets/)."""
import os
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))

from holoconv import pipeline, settings, steps


@unittest.skipUnless(os.name == "posix", "uses POSIX file locks")
class ConversionLockTest(unittest.TestCase):
    def test_package_lock_is_held_during_build_and_released_on_error(self):
        import fcntl

        with tempfile.TemporaryDirectory() as tmp:
            s = settings.Settings(work=tmp)
            ext = mock.Mock(repo="test", pkg="example")
            log = Path(tmp) / "logs/test/example.log"

            def fail_build(*args):
                with log.open("a") as other:
                    with self.assertRaises(BlockingIOError):
                        fcntl.flock(other, fcntl.LOCK_EX | fcntl.LOCK_NB)
                raise RuntimeError("failed build")

            with mock.patch.object(pipeline, "_convert_ext", side_effect=fail_build):
                with self.assertRaisesRegex(RuntimeError, "failed build"):
                    pipeline.convert_ext(s, ext, Path(tmp))
            with log.open("a") as other:
                fcntl.flock(other, fcntl.LOCK_EX | fcntl.LOCK_NB)


class DexToJarAssetsTest(unittest.TestCase):
    def test_dex_to_jar_copies_assets_and_manifest(self):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            apk = t / "ext.apk"
            jar = t / "ext.jar"
            log = t / "build.log"
            with zipfile.ZipFile(apk, "w") as za:
                za.writestr("AndroidManifest.xml", b"manifest-bytes")
                za.writestr("assets/", b"")
                za.writestr("assets/i18n/messages_en.properties", b"hello=world\n")
                za.writestr("assets/synchrony.js", b"console.log(1);")
                za.writestr("res/layout/main.xml", b"<xml/>")

            def fake_run(cmd, timeout, log=None, nice=None):
                with zipfile.ZipFile(jar, "w") as zj:
                    zj.writestr("com/example/Main.class", b"class-bytes")
                return 0, "ok"

            S = settings.load()
            with mock.patch.object(steps, "run", side_effect=fake_run):
                steps.dex_to_jar(S, apk, jar, log)

            with zipfile.ZipFile(jar, "r") as zj:
                names = set(zj.namelist())
                self.assertIn("AndroidManifest.xml", names)
                self.assertIn("assets/i18n/messages_en.properties", names)
                self.assertIn("assets/synchrony.js", names)
                self.assertNotIn("res/layout/main.xml", names)
                self.assertEqual(zj.read("assets/i18n/messages_en.properties"), b"hello=world\n")


class TypeTableTest(unittest.TestCase):
    def test_only_generic_reference_candidates_reach_javap(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            jar = root / "extension.jar"
            with zipfile.ZipFile(jar, "w") as z:
                z.writestr("AndroidManifest.xml", b"manifest")
                for i in range(201):
                    z.writestr(f"x/Class{i}.class", b"unrelated")
                z.writestr("x/Use$1.class", b"Luy/kohesive/injekt/api/FullTypeReference<Lx/Type;>;")
            result = mock.Mock(stdout="class x.Use$1 extends uy.kohesive.injekt.api.FullTypeReference<x.Type>")
            with (mock.patch.object(steps, "run", return_value=(0, "")),
                  mock.patch.object(steps.axml, "package_and_entry", return_value=("x", ["x.Main"])),
                  mock.patch.object(steps.subprocess, "run", return_value=result) as javap):
                info = steps.prepare(settings.load(), jar, root, None)
            self.assertEqual(info["classes"], 202)
            javap.assert_called_once()
            args = javap.call_args.args[0]
            self.assertEqual(args[args.index(str(jar)) + 1:], ["x.Use$1"])
            table = root / "conv/src/main/kotlin/probe/TypeTable.kt"
            self.assertIn(r'"x.Use\$1" -> x.Type::class.java', table.read_text())


class JsRuntimeDetectionTest(unittest.TestCase):
    def test_runtime_is_5_only_when_holo_img_is_referenced(self):
        plain = b"function holoMain(){holoHost.http(a,b);}"
        with_img = b"function holoMain(){holoHost.img(a,b);}"
        self.assertEqual(pipeline.runtime_for_js(plain), 4)
        self.assertEqual(pipeline.runtime_for_js(with_img), 5)


if __name__ == "__main__":
    unittest.main()
