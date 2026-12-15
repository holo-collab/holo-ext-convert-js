package androidx.preference;

import android.content.Context;
import android.widget.EditText;

public class EditTextPreference extends DialogPreference {
    private OnBindEditTextListener bindListener;

    public EditTextPreference(Context context) { super(context); }

    @Override boolean hasValue() { return true; }

    public String getText() {
        android.content.SharedPreferences p = prefs();
        String def = defaultValue instanceof String ? (String) defaultValue : null;
        return p != null && key != null ? p.getString(key, def) : def;
    }

    public void setText(String text) { if (key != null && prefs() != null) save(text); }
    @Override void save(Object v) { prefs().edit().putString(key, (String) v).apply(); }

    public void setOnBindEditTextListener(OnBindEditTextListener l) { bindListener = l; }
    OnBindEditTextListener getOnBindEditTextListener() { return bindListener; }

    public interface OnBindEditTextListener {
        void onBindEditText(EditText editText);
    }
}
