package androidx.preference;

import android.content.Context;
import java.util.LinkedHashSet;
import java.util.Set;

public class MultiSelectListPreference extends DialogPreference {
    private CharSequence[] entries;
    private CharSequence[] entryValues;

    public MultiSelectListPreference(Context context) { super(context); }

    @Override boolean hasValue() { return true; }

    public void setEntries(CharSequence[] entries) { this.entries = entries; }
    public CharSequence[] getEntries() { return entries; }
    public void setEntryValues(CharSequence[] entryValues) { this.entryValues = entryValues; }
    public CharSequence[] getEntryValues() { return entryValues; }

    @SuppressWarnings("unchecked")
    public Set<String> getValues() {
        android.content.SharedPreferences p = prefs();
        Set<String> def = defaultValue instanceof Set ? (Set<String>) defaultValue : new LinkedHashSet<String>();
        return p != null && key != null ? p.getStringSet(key, def) : def;
    }

    public void setValues(Set<String> values) { if (key != null && prefs() != null) save(values); }
    @SuppressWarnings("unchecked")
    @Override void save(Object v) { prefs().edit().putStringSet(key, (Set<String>) v).apply(); }

    public int findIndexOfValue(String value) {
        if (value != null && entryValues != null)
            for (int i = entryValues.length - 1; i >= 0; i--) if (entryValues[i].toString().equals(value)) return i;
        return -1;
    }
}
