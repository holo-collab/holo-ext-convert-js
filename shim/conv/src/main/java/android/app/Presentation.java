package android.app;

import android.content.Context;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;

/** Minimal Presentation stand-in for offscreen virtual display WebViews. */
public class Presentation extends Dialog {
    public Presentation(Context outerContext, Display display) {
        super(outerContext);
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view);
    }
}
