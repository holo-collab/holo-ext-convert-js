package android.view;

/** WindowManager layout parameters stand-in. */
public interface WindowManager {
    class LayoutParams extends ViewGroup.LayoutParams {
        public static final int FLAG_NOT_TOUCHABLE = 16;
        public float alpha = 1.0f;

        public LayoutParams() { super(MATCH_PARENT, MATCH_PARENT); }
        public LayoutParams(int width, int height) { super(width, height); }
    }
}
