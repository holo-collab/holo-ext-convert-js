package probe.rhino;

import probe.JsHostJson;

public final class NativeJSON {
    private NativeJSON() {}
    public static Object stringify(Context cx, Scriptable scope, Object value, Object replacer, Object space) {
        cx.check();
        if (replacer != null || space != null) throw new UnsupportedOperationException("JSON formatting is not supported");
        return value == Undefined.VALUE ? value : JsHostJson.write(NativeObject.unwrap(value));
    }
}
