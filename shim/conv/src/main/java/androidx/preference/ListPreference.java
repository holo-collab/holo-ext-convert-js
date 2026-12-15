package androidx.preference;

import android.content.Context;

public class ListPreference extends DialogPreference {
    private CharSequence[] entries;
    private CharSequence[] entryValues;

    public ListPreference(Context context) { super(context); }

    @Override boolean hasValue() { return true; }

    public CharSequence[] getEntries() { return entries; }
    public void setEntries(CharSequence[] entries) { this.entries = entries; }
    public CharSequence[] getEntryValues() { return entryValues; }
    public void setEntryValues(CharSequence[] entryValues) { this.entryValues = entryValues; }

    public int findIndexOfValue(String value) {
        if (value != null && entryValues != null)
            for (int i = entryValues.length - 1; i >= 0; i--) if (entryValues[i].toString().equals(value)) return i;
        return -1;
    }

    public void setValueIndex(int index) { if (entryValues != null) setValue(entryValues[index].toString()); }

    public String getValue() {
        android.content.SharedPreferences p = prefs();
        String def = defaultValue instanceof String ? (String) defaultValue : null;
        return p != null && key != null ? p.getString(key, def) : def;
    }

    public void setValue(String value) { if (key != null && prefs() != null) save(value); }
    @Override void save(Object v) { prefs().edit().putString(key, (String) v).apply(); }

    public CharSequence getEntry() {
        int i = findIndexOfValue(getValue());
        return i >= 0 && entries != null && i < entries.length ? entries[i] : null;
    }

    /** As the real class: a "%s" in the summary stands for the chosen entry. */
    @Override public CharSequence getSummary() {
        if (summary == null || summary.length() == 0) return summary;
        CharSequence e = getEntry();
        return summary.toString().replace("%s", e == null ? "" : e.toString());
    }
}
