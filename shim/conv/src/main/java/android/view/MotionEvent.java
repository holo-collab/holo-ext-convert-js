package android.view;

/** Minimal MotionEvent stand-in for offscreen WebView touch synthesis. */
public final class MotionEvent {
    public static final class PointerProperties {
        public int id;
        public int toolType;
        public PointerProperties() {}
    }

    public static final class PointerCoords {
        public float x;
        public float y;
        public float pressure;
        public float size;
        public float touchMajor;
        public float touchMinor;
        public float toolMajor;
        public float toolMinor;
        public float orientation;
        public PointerCoords() {}
    }

    private MotionEvent() {}

    public static MotionEvent obtain(
            long downTime,
            long eventTime,
            int action,
            int pointerCount,
            PointerProperties[] pointerProperties,
            PointerCoords[] pointerCoords,
            int metaState,
            int buttonState,
            float xPrecision,
            float yPrecision,
            int deviceId,
            int edgeFlags,
            int source,
            int flags) {
        return new MotionEvent();
    }

    public void recycle() {}
}
