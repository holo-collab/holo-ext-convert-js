package androidx.preference;

import android.content.Context;
import android.content.SharedPreferences;

/** The root of a source's settings: remembers which preferences file the rows' values live in. */
public class PreferenceScreen extends PreferenceGroup {
    final SharedPreferences prefs;

    public PreferenceScreen(Context context, SharedPreferences prefs) {
        super(context);
        this.prefs = prefs;
    }

    public SharedPreferences getSharedPreferences() { return prefs; }
}
