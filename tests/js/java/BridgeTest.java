import app.cash.quickjs.QuickJs;
import app.cash.quickjs.QuickJsException;
import probe.JsHost;
import probe.JsHostJson;
import probe.rhino.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class BridgeTest {
    static void eq(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("wanted " + want + ", got " + got);
    }
    static void fails(Runnable run, String text) {
        try { run.run(); throw new AssertionError("did not fail: " + text); }
        catch (RuntimeException e) { if (!e.getMessage().contains(text)) throw e; }
    }
    static String eval(String script, String file) {
        try {
            // Like the real host, every call has a fresh language-only JS context.
            String harness = "const vm=require('vm'),fs=require('fs');try{let v=vm.runInNewContext(fs.readFileSync(0,'utf8'),Object.create(null),{timeout:1000});process.stdout.write(JSON.stringify({ok:true,value:v===undefined?null:v}));}catch(e){process.stdout.write(JSON.stringify({ok:false,error:String(e)}));}";
            Process p = new ProcessBuilder("node", "-e", harness).start();
            p.getOutputStream().write(script.getBytes(StandardCharsets.UTF_8));
            p.getOutputStream().close();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) throw new AssertionError(new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8));
            return out;
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    public static void main(String[] args) {
        JsHost.engine = null;
        System.setProperty("probe.jvm", "1");
        try (QuickJs js = QuickJs.create()) { fails(() -> js.evaluate("1+2"), "JVM reference host"); }
        System.clearProperty("probe.jvm");
        try (QuickJs js = QuickJs.create()) { eq("動画", js.evaluate("'動画'", "player.js")); }
        eq(java.util.Arrays.asList("js_eval: request", "js_eval: ok"), probe.HostNative.logs);
        try (QuickJs js = QuickJs.create()) {
            probe.HostNative.expected = "?\n'動画'";
            eq("動画", js.evaluate("'動画'", "bad\nfile"));
            probe.HostNative.response = "{\"ok\":false,\"error\":\"host refused\"}";
            fails(() -> js.evaluate("'動画'", "?"), "host refused");
            eq("js_eval: error", probe.HostNative.logs.get(probe.HostNative.logs.size() - 1));
            probe.HostNative.length = -1;
            fails(() -> js.evaluate("'動画'", "?"), "answer length");
            probe.HostNative.length = (1 << 20) + 1;
            fails(() -> js.evaluate("'動画'", "?"), "answer length");
            fails(() -> js.evaluate("x".repeat(4 << 20)), "larger than 4 MB");
        }
        probe.HostNative.length = -2;
        JsHost.engine = BridgeTest::eval;
        try {
            try (QuickJs js = QuickJs.create()) {
                eq(3, js.evaluate("1+2"));
                eq(1.5, js.evaluate("1.5"));
                eq("abc", js.evaluate("'abc'"));
                eq(true, js.evaluate("true"));
                Object[] a = (Object[]) js.evaluate("[1,'a',null]"); eq(1, a[0]); eq("a", a[1]);
                eq(1, ((Map<?, ?>) js.evaluate("({k:1})")).get("k"));
                fails(() -> js.evaluate("throw Error('bad script')"), "bad script");
                js.close(); fails(() -> js.evaluate("1"), "closed");
            }
            Context cx = Context.enter();
            eq(cx, Context.getCurrentContext());
            Scriptable scope = cx.initSafeStandardObjects();
            cx.setOptimizationLevel(-1);
            scope.put("window", scope, scope);
            cx.evaluateString(scope, "window.svg={file:'https://media.example/video.m3u8', sig:3}; function bump(){svg.sig++;}", "player.js", 1, null);
            cx.evaluateString(scope, "bump(); svg.sig", "player.js", 1, null);
            Object svg = scope.get("svg", scope);
            if (!(svg instanceof NativeObject)) throw new AssertionError("object result lost its Rhino type");
            eq("{\"file\":\"https://media.example/video.m3u8\",\"sig\":4}", NativeJSON.stringify(cx, scope, svg, null, null));
            eq(4, ((Scriptable) svg).get("sig", (Scriptable) svg));
            scope.put("seed", scope, 7);
            eq(11, cx.evaluateString(scope, "seed+svg.sig", "player.js", 1, null));
            fails(() -> cx.evaluateString(scope, "throw Error('scope error')", "player.js", 1, null), "scope error");
            eq(4, ((Scriptable) scope.get("svg", scope)).get("sig", scope));
            Scriptable other = cx.initSafeStandardObjects();
            eq("undefined", Context.toString(other.get("svg", other)));
            Context nested = Context.enter();
            Context.exit(); eq(cx, Context.getCurrentContext());
            Context.exit();
            if (Context.getCurrentContext() != null) throw new AssertionError("context leaked");
            fails(() -> cx.evaluateString(scope, "1", "?", 1, null), "exited");
            Context fresh = Context.enter();
            eq("undefined", Context.toString(fresh.initSafeStandardObjects().get("svg", scope)));
            Context.exit();
            System.out.println("PASS script bridge");
        } finally { JsHost.engine = null; }
    }
}
