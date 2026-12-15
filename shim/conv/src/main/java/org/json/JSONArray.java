package org.json;

import java.util.ArrayList;
import java.util.Collection;

/** android.org.json.JSONArray for the usual calls (get, opt, put, length, toString). */
public class JSONArray {
    private final ArrayList<Object> values = new ArrayList<>();

    public JSONArray() {}

    public JSONArray(Collection<?> copyFrom) { for (Object o : copyFrom) values.add(JSONObject.wrap(o)); }

    public JSONArray(String json) throws JSONException {
        Object v = new JSONTokener(json).nextValue();
        if (!(v instanceof JSONArray)) throw new JSONException("Value " + v + " cannot be converted to JSONArray");
        values.addAll(((JSONArray) v).values);
    }

    public JSONArray(JSONTokener t) throws JSONException {
        Object v = t.nextValue();
        if (!(v instanceof JSONArray)) throw new JSONException("Value " + v + " cannot be converted to JSONArray");
        values.addAll(((JSONArray) v).values);
    }

    public int length() { return values.size(); }

    public JSONArray put(boolean v) { values.add(v); return this; }
    public JSONArray put(double v) { values.add(v); return this; }
    public JSONArray put(int v) { values.add(v); return this; }
    public JSONArray put(long v) { values.add(v); return this; }
    public JSONArray put(Object v) { values.add(v == null ? JSONObject.NULL : v); return this; }
    public JSONArray put(int index, Object v) {
        while (values.size() <= index) values.add(JSONObject.NULL);
        values.set(index, v == null ? JSONObject.NULL : v);
        return this;
    }

    public boolean isNull(int i) { Object v = opt(i); return v == null || v == JSONObject.NULL; }
    public Object opt(int i) { return i < 0 || i >= values.size() ? null : values.get(i); }
    public Object get(int i) throws JSONException {
        if (i < 0 || i >= values.size()) throw new JSONException("Index " + i + " out of range [0.." + values.size() + ")");
        return values.get(i);
    }
    public Object remove(int i) { return i < 0 || i >= values.size() ? null : values.remove(i); }

    public boolean getBoolean(int i) throws JSONException { Boolean b = JSONObject.asBoolean(get(i)); if (b == null) throw new JSONException("Value at " + i + " cannot be converted to boolean"); return b; }
    public boolean optBoolean(int i) { return optBoolean(i, false); }
    public boolean optBoolean(int i, boolean d) { Boolean b = JSONObject.asBoolean(opt(i)); return b != null ? b : d; }
    public double getDouble(int i) throws JSONException { Double v = JSONObject.asDouble(get(i)); if (v == null) throw new JSONException("Value at " + i + " cannot be converted to double"); return v; }
    public double optDouble(int i) { return optDouble(i, Double.NaN); }
    public double optDouble(int i, double d) { Double v = JSONObject.asDouble(opt(i)); return v != null ? v : d; }
    public int getInt(int i) throws JSONException { Integer v = JSONObject.asInt(get(i)); if (v == null) throw new JSONException("Value at " + i + " cannot be converted to int"); return v; }
    public int optInt(int i) { return optInt(i, 0); }
    public int optInt(int i, int d) { Integer v = JSONObject.asInt(opt(i)); return v != null ? v : d; }
    public long getLong(int i) throws JSONException { Long v = JSONObject.asLong(get(i)); if (v == null) throw new JSONException("Value at " + i + " cannot be converted to long"); return v; }
    public long optLong(int i) { return optLong(i, 0L); }
    public long optLong(int i, long d) { Long v = JSONObject.asLong(opt(i)); return v != null ? v : d; }
    public String getString(int i) throws JSONException { String v = JSONObject.asString(get(i)); if (v == null) throw new JSONException("Value at " + i + " cannot be converted to string"); return v; }
    public String optString(int i) { return optString(i, ""); }
    public String optString(int i, String d) { String v = JSONObject.asString(opt(i)); return v != null ? v : d; }
    public JSONArray getJSONArray(int i) throws JSONException { Object v = get(i); if (v instanceof JSONArray) return (JSONArray) v; throw new JSONException("Value at " + i + " cannot be converted to JSONArray"); }
    public JSONArray optJSONArray(int i) { Object v = opt(i); return v instanceof JSONArray ? (JSONArray) v : null; }
    public JSONObject getJSONObject(int i) throws JSONException { Object v = get(i); if (v instanceof JSONObject) return (JSONObject) v; throw new JSONException("Value at " + i + " cannot be converted to JSONObject"); }
    public JSONObject optJSONObject(int i) { Object v = opt(i); return v instanceof JSONObject ? (JSONObject) v : null; }

    public String join(String sep) throws JSONException {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) b.append(sep);
            JSONObject.write(values.get(i), b);
        }
        return b.toString();
    }

    @Override public String toString() {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) b.append(',');
            JSONObject.write(values.get(i), b);
        }
        return b.append(']').toString();
    }
}
