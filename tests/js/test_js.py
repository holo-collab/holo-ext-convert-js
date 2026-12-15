"""Portable bridge regression tests; no converter toolchain or network required."""
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class ScriptBridge(unittest.TestCase):
    def test_hoster_scope_and_native_transport(self):
        self.assertTrue((ROOT / 'shim/conv/src/main/java/probe/rhino/Context.java').exists(),
                        'Rhino hoster path must have a host-backed Context')
        with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
            base = Path(tmp)
            src = ROOT / 'shim/conv/src/main/java'
            files = list((src / 'probe/rhino').glob('*.java'))
            files += [src / f'probe/{n}.java' for n in ['JsHost', 'JsHostJson', 'JsEngine', 'JsNative']]
            files += list((src / 'app/cash/quickjs').glob('*.java'))
            files += list((ROOT / 'tests/js/java').rglob('*.java'))
            subprocess.run(['javac', '-d', str(base)] + list(map(str, files)), check=True)
            result = subprocess.run(['java', '-cp', str(base), 'BridgeTest'],
                                    capture_output=True, text=True, check=True)
            self.assertIn('PASS script bridge', result.stdout)

    def test_runner_provides_script_engine(self):
        template = (ROOT / 'runner/Cargo.toml.in').read_text()
        self.assertIn('features = ["quickjs"]', template)
        runner = (ROOT / 'runner/src/main.rs').read_text()
        self.assertIn('js: Some(Arc::new(holo_ext_wasm::js::quickjs::QuickJsEngine))', runner)
        self.assertIn('js_module: Some(Arc::new(holo_ext_wasm::js::quickjs::QuickJsEngine))', runner)
        self.assertIn('js_limits: Default::default()', runner)

    def test_import_and_runtime_contract(self):
        native = (ROOT / 'shim/conv/src/main/java/probe/HostNative.java').read_text()
        self.assertIn('holoHost.jsEval', native)
        for runner in ['Runner', 'AnimeRunner']:
            text = (ROOT / f'shim/conv/src/main/kotlin/probe/{runner}.kt').read_text()
            self.assertIn('"version" -> out.append("4\\n")', text)


if __name__ == '__main__':
    unittest.main()
