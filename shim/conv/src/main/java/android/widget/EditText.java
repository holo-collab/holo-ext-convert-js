package android.widget;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.TransformationMethod;
import android.view.View;

/** Minimal EditText stand-in supporting dialog text input wrappers. */
public class EditText extends View {
    private String text = "";
    private CharSequence error;
    private int selectionStart;
    private int selectionEnd;

    public EditText() {}
    public EditText(Context context) {}

    public void setError(CharSequence e) { error = e; }
    public CharSequence getError() { return error; }
    public void addTextChangedListener(TextWatcher w) {}

    public Editable getText() { return new SimpleEditable(text); }
    public void setText(CharSequence text) { this.text = text == null ? "" : text.toString(); }
    public void setHint(CharSequence hint) {}
    public void setInputType(int type) {}
    public void setHorizontallyScrolling(boolean whether) {}
    public void setTransformationMethod(TransformationMethod method) {}
    public int getCurrentTextColor() { return 0xFF000000; }
    public int getSelectionStart() { return selectionStart; }
    public int getSelectionEnd() { return selectionEnd; }

    public void setSelection(int index) {
        this.selectionStart = index;
        this.selectionEnd = index;
    }

    public void setSelection(int start, int stop) {
        this.selectionStart = start;
        this.selectionEnd = stop;
    }

    public void selectAll() {
        this.selectionStart = 0;
        this.selectionEnd = text.length();
    }

    private static final class SimpleEditable implements Editable {
        private final String s;

        SimpleEditable(String s) { this.s = s; }

        @Override public int length() { return s.length(); }
        @Override public char charAt(int index) { return s.charAt(index); }
        @Override public CharSequence subSequence(int start, int end) { return s.subSequence(start, end); }
        @Override public String toString() { return s; }
    }
}
