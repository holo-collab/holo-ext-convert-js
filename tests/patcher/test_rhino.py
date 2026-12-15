"""A bundled Rhino engine must not shadow the hoster stand-ins after rewriting."""
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class RhinoRewrite(unittest.TestCase):
    def test_bundled_engine_and_hoster_calls(self):
        tools = ROOT / 'work/tools'
        if not (tools / 'asm.jar').exists():
            self.skipTest('run holo-convert setup first')
        with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
            base = Path(tmp)
            classes = base / 'classes'
            classes.mkdir()
            cp = f'{tools / "asm.jar"}:{tools / "asm-commons.jar"}'
            subprocess.run(['javac', '-cp', cp, '-d', str(classes), str(ROOT / 'tools/Patcher.java')], check=True)
            # Compile the real API shape into org.mozilla, as in an upstream bundled jar.
            src = base / 'src/org/mozilla/javascript'
            src.mkdir(parents=True)
            for path in (ROOT / 'shim/conv/src/main/java/probe/rhino').glob('*.java'):
                (src / path.name).write_text(path.read_text().replace('package probe.rhino;', 'package org.mozilla.javascript;'))
            (base / 'src/Hoster.java').write_text('''
import org.mozilla.javascript.*;
public class Hoster {
  public static String run() {
    Context cx = Context.enter();
    try {
      Scriptable scope = cx.initSafeStandardObjects();
      cx.setOptimizationLevel(-1);
      scope.put("window", scope, scope);
      cx.evaluateString(scope, "window.svg={sig:42}", "JavaScript", 1, null);
      Object svg = scope.get("svg", scope);
      return svg instanceof NativeObject ? NativeJSON.stringify(Context.getCurrentContext(), scope, svg, null, null).toString() : Context.toString(svg);
    } finally { Context.exit(); }
  }
}''')
            # Reuse the portable host doubles, not the native imports.
            prod = ROOT / 'shim/conv/src/main/java'
            deps = [prod / f'probe/{n}.java' for n in ['JsHost', 'JsNative', 'JsEngine', 'JsHostJson']]
            deps += list((prod / 'app/cash/quickjs').glob('*.java'))
            deps += [p for p in (ROOT / 'tests/js/java').rglob('*.java') if p.name != 'BridgeTest.java']
            subprocess.run(['javac', '-d', str(classes)] + list(map(str, deps + list((base / 'src').rglob('*.java')))), check=True)
            inp = base / 'in'
            inp.mkdir()
            with zipfile.ZipFile(inp / 'extension.jar', 'w') as z:
                for path in classes.rglob('*.class'):
                    name = path.relative_to(classes).as_posix()
                    if name == 'Hoster.class' or name.startswith('org/mozilla/'):
                        z.write(path, name)
            subprocess.run(['java', '-cp', f'{cp}:{classes}', 'Patcher', str(inp), str(base / 'out')], check=True, capture_output=True)
            jar = base / 'out/extension.jar'
            with zipfile.ZipFile(jar) as z:
                self.assertFalse(any(n.startswith('org/mozilla/') for n in z.namelist()))
                self.assertFalse(any(n.startswith('probe/rhino/') for n in z.namelist()))
            code = subprocess.run(['javap', '-c', '-cp', str(jar), 'Hoster'], check=True, capture_output=True, text=True).stdout
            self.assertNotIn('org/mozilla/', code)
            for method in ['Context.enter', 'Context.evaluateString', 'Scriptable.get', 'NativeJSON.stringify']:
                self.assertIn('probe/rhino/' + method, code)
            # Run the rewritten upstream-shaped hoster against the actual stand-ins.
            subprocess.run(['javac', '-cp', str(classes), '-d', str(classes)] + list(map(str, (prod / 'probe/rhino').glob('*.java'))), check=True)
            (base / 'Run.java').write_text('''
public class Run {
  public static void main(String[] args) {
    probe.JsHost.engine = (s, f) -> "{\\\"ok\\\":true,\\\"value\\\":[false,{\\\"sig\\\":42}]}";
    if (!"{\\\"sig\\\":42}".equals(Hoster.run())) throw new AssertionError();
  }
}''')
            subprocess.run(['javac', '-cp', f'{jar}:{classes}', '-d', str(classes), str(base / 'Run.java')], check=True)
            subprocess.run(['java', '-cp', f'{jar}:{classes}', 'Run'], check=True)
