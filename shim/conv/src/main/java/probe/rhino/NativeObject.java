package probe.rhino;

import java.util.Map;

/** JSON object value returned by the host, retaining the type tests used by VidGuard. */
public final class NativeObject implements Scriptable {
    private final Map<String, Object> values;
    private NativeObject(Map<String, Object> values) { this.values = values; }
    @SuppressWarnings("unchecked")
    static Object wrap(Object value) {
        if (value instanceof Map) return new NativeObject((Map<String, Object>) value);
        return value;
    }
    static Object unwrap(Object value) {
        return value instanceof NativeObject ? ((NativeObject) value).values : value;
    }
    public Object get(String name, Scriptable start) { return values.containsKey(name) ? wrap(values.get(name)) : Undefined.VALUE; }
    public void put(String name, Scriptable start, Object value) { values.put(name, unwrap(value)); }
}
