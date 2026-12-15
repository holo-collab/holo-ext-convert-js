package probe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Script results are decoded identically for the native host and the self-test engine. */
public final class JsHost {
    public static JsEngine engine;

    private JsHost() {}

    public static Object eval(String script, String fileName) {
        String answer = engine == null ? JsNative.eval(script, fileName) : engine.eval(script, fileName);
        Object parsed = JsHostJson.parse(answer);
        if (!(parsed instanceof Map)) throw new app.cash.quickjs.QuickJsException("bad js_eval answer");
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (engine == null) JsNative.log(Boolean.TRUE.equals(m.get("ok")) ? "js_eval: ok" : "js_eval: error");
        if (Boolean.TRUE.equals(m.get("ok"))) return convert(m.get("value"));
        throw new app.cash.quickjs.QuickJsException(String.valueOf(m.get("error")));
    }

    private static Object convert(Object v) {
        if (v instanceof Double) {
            double d = (Double) v;
            if (d == Math.rint(d) && Math.abs(d) < 2147483647.0) return (int) d;
            return v;
        }
        if (v instanceof List) {
            List<?> l = (List<?>) v;
            Object[] out = new Object[l.size()];
            for (int i = 0; i < out.length; i++) out[i] = convert(l.get(i));
            return out;
        }
        if (v instanceof Map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) out.put((String) e.getKey(), convert(e.getValue()));
            return out;
        }
        return v;
    }
}
