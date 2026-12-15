package androidx.preference;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

public abstract class PreferenceGroup extends Preference {
    final List<Preference> children = new ArrayList<>();

    public PreferenceGroup(Context context) { super(context); }

    public boolean addPreference(Preference preference) {
        preference.parent = this;
        children.add(preference);
        return true;
    }

    public boolean removePreference(Preference preference) { return children.remove(preference); }
    public void removeAll() { children.clear(); }
    public int getPreferenceCount() { return children.size(); }
    public Preference getPreference(int index) { return children.get(index); }

    public Preference findPreference(CharSequence key) {
        for (Preference p : children) {
            if (key != null && key.toString().equals(p.key)) return p;
            if (p instanceof PreferenceGroup) {
                Preference f = ((PreferenceGroup) p).findPreference(key);
                if (f != null) return f;
            }
        }
        return null;
    }
}
