package probe;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** SharedPreferences kept by the host: each value is stored as a typed string under "file/key". */
public final class HostPrefs implements SharedPreferences {
    private final String file;

    public HostPrefs(String file) { this.file = file; }

    private String raw(String key) { return Host.prefGet(file + "/" + key); }

    @Override public Map<String, ?> getAll() { return new HashMap<>(); }
    @Override public String getString(String key, String def) { String r = raw(key); return r != null && r.startsWith("s:") ? r.substring(2) : def; }
    @Override public Set<String> getStringSet(String key, Set<String> def) {
        String r = raw(key);
        if (r == null || !r.startsWith("S:")) return def;
        Set<String> out = new LinkedHashSet<>();
        if (r.length() > 2) for (String p : r.substring(2).split("\u0001", -1)) out.add(p);
        return out;
    }
    @Override public int getInt(String key, int def) { String r = raw(key); return r != null && r.startsWith("i:") ? Integer.parseInt(r.substring(2)) : def; }
    @Override public long getLong(String key, long def) { String r = raw(key); return r != null && r.startsWith("l:") ? Long.parseLong(r.substring(2)) : def; }
    @Override public float getFloat(String key, float def) { String r = raw(key); return r != null && r.startsWith("f:") ? Float.parseFloat(r.substring(2)) : def; }
    @Override public boolean getBoolean(String key, boolean def) { String r = raw(key); return r != null && r.startsWith("b:") ? r.equals("b:true") : def; }
    @Override public boolean contains(String key) { return raw(key) != null; }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}

    @Override public Editor edit() {
        return new Editor() {
            private Editor put(String k, String v) { Host.prefSet(file + "/" + k, v); return this; }
            @Override public Editor putString(String k, String v) { return v == null ? remove(k) : put(k, "s:" + v); }
            @Override public Editor putStringSet(String k, Set<String> v) { return v == null ? remove(k) : put(k, "S:" + String.join("\u0001", v)); }
            @Override public Editor putInt(String k, int v) { return put(k, "i:" + v); }
            @Override public Editor putLong(String k, long v) { return put(k, "l:" + v); }
            @Override public Editor putFloat(String k, float v) { return put(k, "f:" + v); }
            @Override public Editor putBoolean(String k, boolean v) { return put(k, "b:" + v); }
            @Override public Editor remove(String k) { Host.prefSet(file + "/" + k, null); return this; }
            @Override public Editor clear() { return this; }
            @Override public boolean commit() { return true; }
            @Override public void apply() {}
        };
    }
}
