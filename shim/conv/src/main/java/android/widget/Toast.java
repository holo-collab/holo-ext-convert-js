package android.widget;

import android.content.Context;

/** Nothing is shown: the module has no screen. The calls are accepted and do nothing. */
public class Toast {
    public static final int LENGTH_SHORT = 0, LENGTH_LONG = 1;

    private CharSequence text;
    private int duration;

    public Toast(Context context) {}

    public static Toast makeText(Context context, CharSequence text, int duration) {
        Toast t = new Toast(context);
        t.text = text;
        t.duration = duration;
        return t;
    }

    public static Toast makeText(Context context, int resId, int duration) {
        Toast t = new Toast(context);
        t.duration = duration;
        return t;
    }

    public void show() {}
    public void cancel() {}
    public void setText(CharSequence s) { this.text = s; }
    public void setText(int resId) {}
    public void setDuration(int d) { this.duration = d; }
    public int getDuration() { return duration; }
    public void setGravity(int gravity, int x, int y) {}
}
