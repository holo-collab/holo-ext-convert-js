package android.text;

/** Multi-line text layout stand-in reporting approximate line count and height from line breaks and width. */
public class StaticLayout extends Layout {
    private final int lineCount;
    private final int height;

    public StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float spacingmult, float spacingadd, boolean includepad) {
        this(source, 0, source == null ? 0 : source.length(), paint, width, spacingmult, spacingadd);
    }

    private StaticLayout(CharSequence source, int start, int end, TextPaint paint, int width, float spacingmult, float spacingadd) {
        int len = source == null ? 0 : Math.max(0, end - start);
        float textSize = paint == null ? 16f : paint.getTextSize();
        int lineHeight = Math.max(1, Math.round(textSize * Math.max(1f, spacingmult) + spacingadd));
        int lines = Math.max(1, width <= 0 ? 1 : 1 + (int) ((len * textSize * 0.6f) / width));
        this.lineCount = lines;
        this.height = lines * lineHeight;
    }

    public int getLineCount() { return lineCount; }

    @Override
    public int getHeight() { return height; }

    public static final class Builder {
        private final CharSequence source;
        private final int start;
        private final int end;
        private final TextPaint paint;
        private final int width;
        private float spacingAdd = 0f;
        private float spacingMult = 1f;

        private Builder(CharSequence source, int start, int end, TextPaint paint, int width) {
            this.source = source;
            this.start = start;
            this.end = end;
            this.paint = paint;
            this.width = width;
        }

        public static Builder obtain(CharSequence source, int start, int end, TextPaint paint, int width) {
            return new Builder(source, start, end, paint, width);
        }

        public Builder setAlignment(Alignment alignment) { return this; }
        public Builder setLineSpacing(float spacingAdd, float spacingMult) {
            this.spacingAdd = spacingAdd;
            this.spacingMult = spacingMult;
            return this;
        }
        public Builder setIncludePad(boolean includePad) { return this; }
        public Builder setBreakStrategy(int breakStrategy) { return this; }
        public Builder setHyphenationFrequency(int hyphenationFrequency) { return this; }

        public StaticLayout build() {
            return new StaticLayout(source, start, end, paint, width, spacingMult, spacingAdd);
        }
    }
}
