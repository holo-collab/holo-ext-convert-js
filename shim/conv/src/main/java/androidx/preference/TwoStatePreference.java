package androidx.preference;

import android.content.Context;

public class TwoStatePreference extends Preference {
    CharSequence summaryOn;
    CharSequence summaryOff;
    boolean disableDependentsState;

    public TwoStatePreference(Context context) { super(context); }

    private static boolean nonEmpty(CharSequence s) { return s != null && s.length() > 0; }

    @Override boolean hasValue() { return true; }

    public boolean isChecked() {
        android.content.SharedPreferences p = prefs();
        boolean def = defaultValue instanceof Boolean && (Boolean) defaultValue;
        return p != null && key != null ? p.getBoolean(key, def) : def;
    }

    public void setChecked(boolean checked) { if (key != null && prefs() != null) save(checked); }
    @Override void save(Object v) { prefs().edit().putBoolean(key, (Boolean) v).apply(); }

    public CharSequence getSummaryOn() { return summaryOn; }
    public void setSummaryOn(CharSequence summary) { summaryOn = summary; }
    public CharSequence getSummaryOff() { return summaryOff; }
    public void setSummaryOff(CharSequence summary) { summaryOff = summary; }
    public boolean getDisableDependentsState() { return disableDependentsState; }
    public void setDisableDependentsState(boolean d) { disableDependentsState = d; }

    /** As the real class: the on/off texts win when set for the current state, else the plain summary. */
    @Override public CharSequence getSummary() {
        boolean on = isChecked();
        if (on && nonEmpty(summaryOn)) return summaryOn;
        if (!on && nonEmpty(summaryOff)) return summaryOff;
        return summary;
    }
}
