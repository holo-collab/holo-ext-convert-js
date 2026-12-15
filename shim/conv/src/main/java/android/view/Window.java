package android.view;

import android.graphics.drawable.Drawable;

/** Minimal window stand-in backing Dialog.getWindow(). */
public class Window {
    private WindowManager.LayoutParams attributes = new WindowManager.LayoutParams();

    public void addFlags(int flags) {}
    public void clearFlags(int flags) {}
    public WindowManager.LayoutParams getAttributes() { return attributes; }
    public void setAttributes(WindowManager.LayoutParams a) { if (a != null) attributes = a; }
    public void setBackgroundDrawable(Drawable drawable) {}
    public void setDimAmount(float amount) {}
    public void setLayout(int width, int height) {}
}
