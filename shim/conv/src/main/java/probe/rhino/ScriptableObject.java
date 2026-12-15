package probe.rhino;

import probe.JsHostJson;

/** Scope-local script history. Runtime host calls are fresh: replay retains functions and aliases
 *  for deterministic unpackers. No state is shared between scopes or after Context.exit().
 *  Time and random values are recomputed on replay; this is not a general Rhino embedding. */
public class ScriptableObject implements Scriptable {
    final Context context;
    private final StringBuilder history = new StringBuilder();

    ScriptableObject(Context context) { this.context = context; }

    Object run(String source, String file, boolean remember) {
        context.check();
        if (history.length() + source.length() > (1 << 20))
            throw new IllegalStateException("script scope history is too large");
        Object result = Context.result(history.toString() + "\n;" + source, file);
        if (remember) history.append("\n;").append(source).append('\n');
        return result;
    }

    public Object get(String name, Scriptable start) { return run("globalThis[" + JsHostJson.write(name) + "]", "?", false); }
    public void put(String name, Scriptable start, Object value) {
        context.check();
        String expr = value == this ? "globalThis" : JsHostJson.write(NativeObject.unwrap(value));
        if (value instanceof Scriptable && value != this)
            throw new IllegalArgumentException("foreign script scope");
        // Binding is deferred until evaluation, just like the other scope history entries.
        String source = "globalThis[" + JsHostJson.write(name) + "]=" + expr + ";";
        if (history.length() + source.length() > (1 << 20))
            throw new IllegalStateException("script scope history is too large");
        history.append("\n;").append(source).append('\n');
    }
    public static void putProperty(Scriptable scope, String name, Object value) { scope.put(name, scope, value); }
    public static Object getProperty(Scriptable scope, String name) { return scope.get(name, scope); }
}
