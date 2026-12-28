package android.view;
public class View {
    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0;
        public static final int EXACTLY = 1 << 30;
        public static final int AT_MOST = 2 << 30;
        private static final int MODE_MASK = 3 << 30;

        public static int makeMeasureSpec(int size, int mode) {
            return (size & ~MODE_MASK) | (mode & MODE_MASK);
        }
    }

    public interface OnClickListener {
        void onClick(View v);
    }

    private int width;
    private int height;
    private ViewGroup.LayoutParams layoutParams;
    private int importantForAccessibility;
    private float translationX;
    private float translationY;

    public android.content.Context getContext() { return android.app.Application.instance; }
    public android.content.res.Resources getResources() { return android.content.res.Resources.getSystem(); }
    public View findViewById(int id) { return this; }
    public View getRootView() { return this; }
    public void invalidate() {}
    public void draw(android.graphics.Canvas canvas) {}
    public boolean dispatchTouchEvent(MotionEvent event) { return false; }
    public void setEnabled(boolean e) {}
    public void setOnClickListener(OnClickListener l) {}
    public void setContentDescription(CharSequence contentDescription) {}
    public void setHorizontalScrollBarEnabled(boolean enabled) {}
    public void setVerticalScrollBarEnabled(boolean enabled) {}
    public void setPadding(int left, int top, int right, int bottom) {}
    public void setPaddingRelative(int start, int top, int end, int bottom) {}
    public int getPaddingStart() { return 0; }
    public int getPaddingTop() { return 0; }
    public int getPaddingEnd() { return 0; }
    public int getPaddingBottom() { return 0; }
    public boolean post(Runnable action) { if (action != null) action.run(); return true; }
    public ViewParent getParent() { return null; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void measure(int widthMeasureSpec, int heightMeasureSpec) {
        this.width = widthMeasureSpec & ~MeasureSpec.MODE_MASK;
        this.height = heightMeasureSpec & ~MeasureSpec.MODE_MASK;
    }
    public void layout(int l, int t, int r, int b) {
        this.width = r - l;
        this.height = b - t;
    }
    public ViewGroup.LayoutParams getLayoutParams() { return layoutParams; }
    public void setLayoutParams(ViewGroup.LayoutParams params) { this.layoutParams = params; }
    public void setBackgroundColor(int color) {}
    public int getImportantForAccessibility() { return importantForAccessibility; }
    public void setImportantForAccessibility(int mode) { this.importantForAccessibility = mode; }
    public float getTranslationX() { return translationX; }
    public void setTranslationX(float translationX) { this.translationX = translationX; }
    public float getTranslationY() { return translationY; }
    public void setTranslationY(float translationY) { this.translationY = translationY; }
}
