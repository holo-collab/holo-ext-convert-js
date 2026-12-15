package android.graphics;

/** Minimal Paint stand-in storing style, color, text size and typeface. */
public class Paint {
    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Join { MITER, ROUND, BEVEL }
    public enum Cap { BUTT, ROUND, SQUARE }
    public enum Align { LEFT, CENTER, RIGHT }

    public static class FontMetrics {
        public float top = -12f;
        public float ascent = -10f;
        public float descent = 3f;
        public float bottom = 4f;
        public float leading = 0f;
    }

    private float textSize = 12f;
    private float letterSpacing = 0f;
    private int color = 0xFF000000;
    private Style style = Style.FILL;
    private Typeface typeface = Typeface.DEFAULT;
    private ColorFilter colorFilter;

    public Paint() {}
    public Paint(int flags) {}
    public Paint(Paint paint) {
        if (paint != null) {
            this.textSize = paint.textSize;
            this.letterSpacing = paint.letterSpacing;
            this.color = paint.color;
            this.style = paint.style;
            this.typeface = paint.typeface;
            this.colorFilter = paint.colorFilter;
        }
    }

    public void setStyle(Style style) { if (style != null) this.style = style; }
    public Style getStyle() { return style; }
    public void setColor(int color) { this.color = color; }
    public int getColor() { return color; }
    public void setStrokeJoin(Join join) {}
    public void setStrokeCap(Cap cap) {}
    public void setStrokeWidth(float width) {}
    public void setStrokeMiter(float miter) {}
    public void setAlpha(int a) {}
    public boolean isAntiAlias() { return false; }
    public void setAntiAlias(boolean aa) {}
    public ColorFilter setColorFilter(ColorFilter filter) { this.colorFilter = filter; return filter; }
    public void setTextSize(float textSize) { this.textSize = textSize; }
    public float getTextSize() { return textSize; }
    public void setLetterSpacing(float letterSpacing) { this.letterSpacing = letterSpacing; }
    public float getLetterSpacing() { return letterSpacing; }
    public float getFontSpacing() { return textSize * 1.2f; }
    public void setTextScaleX(float scaleX) {}
    public void setTextAlign(Align align) {}
    public Typeface setTypeface(Typeface typeface) { this.typeface = typeface; return typeface; }
    public Typeface getTypeface() { return typeface; }
    public float measureText(String text) { return text == null ? 0f : text.length() * (textSize * 0.6f); }
    public FontMetrics getFontMetrics() { return new FontMetrics(); }
}
