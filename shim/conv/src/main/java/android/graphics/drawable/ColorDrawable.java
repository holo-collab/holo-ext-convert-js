package android.graphics.drawable;

/** Solid-color drawable stand-in. */
public class ColorDrawable extends Drawable {
    private int color;

    public ColorDrawable() {}
    public ColorDrawable(int color) { this.color = color; }
    public int getColor() { return color; }
}
