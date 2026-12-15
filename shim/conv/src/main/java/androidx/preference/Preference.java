package androidx.preference;

import android.content.Context;
import android.content.SharedPreferences;

/** A setting row. The module has no screen: a row only keeps what the extension set on it, and the value
 *  lives in the source's SharedPreferences (kept by the app), read when the row is described. */
public class Preference {
    private final Context context;
    String key;
    CharSequence title;
    CharSequence summary;
    boolean enabled = true;
    boolean visible = true;
    Object defaultValue;
    boolean persistent = true;
    OnPreferenceChangeListener changeListener;
    OnPreferenceClickListener clickListener;
    PreferenceGroup parent;

    public Preference(Context context) { this.context = context; }

    public Context getContext() { return context; }
    public void setOnPreferenceChangeListener(OnPreferenceChangeListener l) { changeListener = l; }
    public OnPreferenceChangeListener getOnPreferenceChangeListener() { return changeListener; }
    public void setOnPreferenceClickListener(OnPreferenceClickListener l) { clickListener = l; }
    public CharSequence getTitle() { return title; }
    public void setTitle(CharSequence title) { this.title = title; }
    public CharSequence getSummary() { return summary; }
    public void setSummary(CharSequence summary) { this.summary = summary; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public void setDefaultValue(Object defaultValue) { this.defaultValue = defaultValue; }
    public void setPersistent(boolean persistent) { this.persistent = persistent; }
    public boolean isPersistent() { return persistent; }
    public void setSingleLineTitle(boolean singleLine) {}
    public void setIconSpaceReserved(boolean reserved) {}

    /** The preferences file the row's value lives in (the screen's). */
    protected SharedPreferences prefs() {
        Preference p = this;
        while (p.parent != null) p = p.parent;
        return p instanceof PreferenceScreen ? ((PreferenceScreen) p).prefs : null;
    }

    boolean hasValue() { return false; }

    /** What the person changing the row to [newValue] does: the extension's listener may refuse; otherwise the
     *  value is saved. Returns whether it was saved. */
    public boolean change(Object newValue) {
        if (changeListener != null && !changeListener.onPreferenceChange(this, newValue)) return false;
        if (persistent && key != null) save(newValue);
        return true;
    }

    void save(Object newValue) {}

    public interface OnPreferenceChangeListener {
        boolean onPreferenceChange(Preference preference, Object newValue);
    }

    public interface OnPreferenceClickListener {
        boolean onPreferenceClick(Preference preference);
    }
}
