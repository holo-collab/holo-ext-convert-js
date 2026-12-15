package android.text;

import android.graphics.Canvas;

/** Text layout base class stand-in. */
public abstract class Layout {
    public enum Alignment {
        ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER
    }

    public abstract int getHeight();
    public void draw(Canvas canvas) {}
}
