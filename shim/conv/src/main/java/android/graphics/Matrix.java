package android.graphics;

/** Minimal 2D transform matrix stand-in storing translation offset. */
public class Matrix {
    float tx;
    float ty;

    public Matrix() {}
    public boolean postScale(float sx, float sy, float px, float py) { return true; }
    public boolean postTranslate(float dx, float dy) {
        tx += dx;
        ty += dy;
        return true;
    }
}
