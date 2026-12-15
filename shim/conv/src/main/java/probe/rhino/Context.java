package probe.rhino;

import probe.JsHost;
import probe.JsHostJson;

/** Rhino's hoster-facing API over the language-only script host, without the bundled interpreter. */
public final class Context {
    // Module execution is single threaded; nested enters still need to restore their caller.
    private static Context current;
    private final Context previous;
    private boolean active = true;

    private Context(Context previous) { this.previous = previous; }
    public static Context enter() { current = new Context(current); return current; }
    public static Context getCurrentContext() { return current; }
    public static void exit() {
        if (current == null) throw new IllegalStateException("no script context");
        current.active = false;
        current = current.previous;
    }
    void check() { if (!active) throw new IllegalStateException("script context has exited"); }
    public void setOptimizationLevel(int level) { check(); }
    public ScriptableObject initSafeStandardObjects() { check(); return new ScriptableObject(this); }
    public ScriptableObject initStandardObjects() { return initSafeStandardObjects(); }

    public Object evaluateString(Scriptable scope, String source, String file, int line, Object security) {
        check();
        if (!(scope instanceof ScriptableObject) || ((ScriptableObject) scope).context != this)
            throw new IllegalArgumentException("foreign script scope");
        return ((ScriptableObject) scope).run(source, file, true);
    }

    static Object result(String source, String file) {
        // Preserve undefined separately: the host's JSON representation otherwise turns it into null.
        String script = "(function(){var v=(0,eval)(" + JsHostJson.write(source)
                + ");return [v===undefined,v];})()";
        Object[] result = (Object[]) JsHost.eval(script, file);
        return Boolean.TRUE.equals(result[0]) ? Undefined.VALUE : NativeObject.wrap(result[1]);
    }

    public static String toString(Object value) {
        if (value == Undefined.VALUE) return "undefined";
        if (value == null) return "null";
        if (value instanceof NativeObject) return "[object Object]";
        return String.valueOf(value);
    }
}
