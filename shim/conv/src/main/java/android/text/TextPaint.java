package android.text;

import android.graphics.Paint;

/** TextPaint stand-in extending Paint. */
public class TextPaint extends Paint {
    public int bgColor;

    public TextPaint() { super(); }
    public TextPaint(int flags) { super(flags); }
    public TextPaint(Paint p) { super(p); }
    public boolean hasGlyph(String string) { return string != null && !string.isEmpty(); }
}
