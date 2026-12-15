package android.graphics;

/** Floating-point rectangle stand-in. */
public class RectF {
    public float left;
    public float top;
    public float right;
    public float bottom;

    public RectF() {}
    public RectF(float left, float top, float right, float bottom) { set(left, top, right, bottom); }
    public RectF(Rect r) { if (r != null) set(r.left, r.top, r.right, r.bottom); }

    public void set(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public float width() { return right - left; }
    public float height() { return bottom - top; }
    public boolean isEmpty() { return left >= right || top >= bottom; }
}
