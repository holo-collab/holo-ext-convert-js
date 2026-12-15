package org.json;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** android.org.json.JSONObject for the usual calls (get, opt, put, has, keys, names, toString). */
public class JSONObject {
    public static final Object NULL = new Object() {
        @Override public boolean equals(Object o) { return o == this || o == null; }
        @Override public int hashCode() { return 0; }
        @Override public String toString() { return "null"; }
    };

    private final LinkedHashMap<String, Object> map = new LinkedHashMap<>();

    public JSONObject() {}

    public JSONObject(String json) throws JSONException {
        Object v = new JSONTokener(json).nextValue();
        if (!(v instanceof JSONObject)) throw new JSONException("Value " + v + " of type " + (v == null ? "null" : v.getClass().getName()) + " cannot be converted to JSONObject");
        map.putAll(((JSONObject) v).map);
    }

    public JSONObject(JSONTokener t) throws JSONException {
        Object v = t.nextValue();
        if (!(v instanceof JSONObject)) throw new JSONException("Value " + v + " cannot be converted to JSONObject");
        map.putAll(((JSONObject) v).map);
    }

    public JSONObject(Map<?, ?> copyFrom) {
        for (Map.Entry<?, ?> e : copyFrom.entrySet()) map.put(String.valueOf(e.getKey()), wrap(e.getValue()));
    }

    static Object wrap(Object o) {
        if (o == null) return NULL;
        if (o instanceof Map) return new JSONObject((Map<?, ?>) o);
        if (o instanceof java.util.Collection) { JSONArray a = new JSONArray(); for (Object x : (java.util.Collection<?>) o) a.put(wrap(x)); return a; }
        return o;
    }

    public int length() { return map.size(); }

    public JSONObject put(String name, boolean v) { map.put(name, v); return this; }
    public JSONObject put(String name, double v) { map.put(name, v); return this; }
    public JSONObject put(String name, int v) { map.put(name, v); return this; }
    public JSONObject put(String name, long v) { map.put(name, v); return this; }
    public JSONObject put(String name, Object v) {
        if (v == null) map.remove(name); else map.put(name, v);
        return this;
    }
    public JSONObject putOpt(String name, Object v) { return name == null || v == null ? this : put(name, v); }

    public Object remove(String name) { return map.remove(name); }
    public boolean isNull(String name) { Object v = map.get(name); return v == null || v == NULL; }
    public boolean has(String name) { return map.containsKey(name); }

    public Object get(String name) throws JSONException {
        Object v = map.get(name);
        if (v == null) throw new JSONException("No value for " + name);
        return v;
    }
    public Object opt(String name) { return map.get(name); }

    public boolean getBoolean(String name) throws JSONException {
        Object v = get(name);
        Boolean b = asBoolean(v);
        if (b == null) throw new JSONException("Value " + v + " at " + name + " of type " + v.getClass().getName() + " cannot be converted to boolean");
        return b;
    }
    public boolean optBoolean(String name) { return optBoolean(name, false); }
    public boolean optBoolean(String name, boolean fallback) { Boolean b = asBoolean(map.get(name)); return b != null ? b : fallback; }

    public double getDouble(String name) throws JSONException {
        Object v = get(name);
        Double d = asDouble(v);
        if (d == null) throw new JSONException("Value " + v + " at " + name + " cannot be converted to double");
        return d;
    }
    public double optDouble(String name) { return optDouble(name, Double.NaN); }
    public double optDouble(String name, double fallback) { Double d = asDouble(map.get(name)); return d != null ? d : fallback; }

    public int getInt(String name) throws JSONException {
        Object v = get(name);
        Integer i = asInt(v);
        if (i == null) throw new JSONException("Value " + v + " at " + name + " cannot be converted to int");
        return i;
    }
    public int optInt(String name) { return optInt(name, 0); }
    public int optInt(String name, int fallback) { Integer i = asInt(map.get(name)); return i != null ? i : fallback; }

    public long getLong(String name) throws JSONException {
        Object v = get(name);
        Long l = asLong(v);
        if (l == null) throw new JSONException("Value " + v + " at " + name + " cannot be converted to long");
        return l;
    }
    public long optLong(String name) { return optLong(name, 0L); }
    public long optLong(String name, long fallback) { Long l = asLong(map.get(name)); return l != null ? l : fallback; }

    public String getString(String name) throws JSONException {
        Object v = get(name);
        String s = asString(v);
        if (s == null) throw new JSONException("Value " + v + " at " + name + " cannot be converted to string");
        return s;
    }
    public String optString(String name) { return optString(name, ""); }
    public String optString(String name, String fallback) { String s = asString(map.get(name)); return s != null ? s : fallback; }

    public JSONArray getJSONArray(String name) throws JSONException {
        Object v = get(name);
        if (v instanceof JSONArray) return (JSONArray) v;
        throw new JSONException("Value " + v + " at " + name + " of type " + v.getClass().getName() + " cannot be converted to JSONArray");
    }
    public JSONArray optJSONArray(String name) { Object v = map.get(name); return v instanceof JSONArray ? (JSONArray) v : null; }

    public JSONObject getJSONObject(String name) throws JSONException {
        Object v = get(name);
        if (v instanceof JSONObject) return (JSONObject) v;
        throw new JSONException("Value " + v + " at " + name + " of type " + v.getClass().getName() + " cannot be converted to JSONObject");
    }
    public JSONObject optJSONObject(String name) { Object v = map.get(name); return v instanceof JSONObject ? (JSONObject) v : null; }

    public JSONArray names() { return map.isEmpty() ? null : new JSONArray(new ArrayList<Object>(map.keySet())); }
    public Iterator<String> keys() { return map.keySet().iterator(); }
    public Set<String> keySet() { return map.keySet(); }

    public JSONArray toJSONArray(JSONArray names) throws JSONException {
        JSONArray out = new JSONArray();
        if (names == null) return null;
        for (int i = 0; i < names.length(); i++) out.put(opt(names.getString(i)));
        return out;
    }

    static Boolean asBoolean(Object v) {
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) { String s = (String) v; if (s.equalsIgnoreCase("true")) return true; if (s.equalsIgnoreCase("false")) return false; }
        return null;
    }
    static Double asDouble(Object v) {
        if (v instanceof Double) return (Double) v;
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) { try { return Double.valueOf((String) v); } catch (NumberFormatException e) { return null; } }
        return null;
    }
    static Integer asInt(Object v) {
        if (v instanceof Integer) return (Integer) v;
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) { try { return (int) Double.parseDouble((String) v); } catch (NumberFormatException e) { return null; } }
        return null;
    }
    static Long asLong(Object v) {
        if (v instanceof Long) return (Long) v;
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) { try { return (long) Double.parseDouble((String) v); } catch (NumberFormatException e) { return null; } }
        return null;
    }
    static String asString(Object v) {
        if (v instanceof String) return (String) v;
        if (v != null && v != NULL && !(v instanceof JSONObject) && !(v instanceof JSONArray)) return String.valueOf(v);
        return null;
    }

    static void quote(String s, StringBuilder b) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': case '\\': b.append('\\').append(c); break;
                case '/': b.append("\\/"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c <= 0x1F) { String h = Integer.toHexString(c); b.append("\\u"); for (int k = h.length(); k < 4; k++) b.append('0'); b.append(h); }
                    else b.append(c);
            }
        }
        b.append('"');
    }

    static void write(Object v, StringBuilder b) {
        if (v == null || v == NULL) b.append("null");
        else if (v instanceof JSONObject || v instanceof JSONArray) b.append(v.toString());
        else if (v instanceof Number || v instanceof Boolean) b.append(v);
        else quote(String.valueOf(v), b);
    }

    @Override public String toString() {
        StringBuilder b = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) b.append(',');
            first = false;
            quote(e.getKey(), b);
            b.append(':');
            write(e.getValue(), b);
        }
        return b.append('}').toString();
    }
}
