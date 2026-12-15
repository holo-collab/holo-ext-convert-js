package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.Window;

/** Minimal dialog stand-in used by offscreen WebView challenge helpers. */
public class Dialog implements DialogInterface {
    private final Context context;
    private final Window window = new Window();
    private boolean showing;

    public Dialog(Context context) { this.context = context; }
    public Dialog(Context context, int themeResId) { this.context = context; }

    public Context getContext() { return context; }
    public Window getWindow() { return window; }
    public void setContentView(View view) {}
    public void setOnCancelListener(DialogInterface.OnCancelListener listener) {}
    public void setOnDismissListener(DialogInterface.OnDismissListener listener) {}
    public void show() { showing = true; }
    public void dismiss() { showing = false; }
    public boolean isShowing() { return showing; }
}
