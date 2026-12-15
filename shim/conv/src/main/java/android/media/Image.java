package android.media;

import java.nio.ByteBuffer;

/** Minimal Image stand-in for offscreen ImageReader references. */
public abstract class Image implements AutoCloseable {
    public static abstract class Plane {
        public abstract ByteBuffer getBuffer();
        public abstract int getPixelStride();
        public abstract int getRowStride();
    }

    public abstract int getWidth();
    public abstract int getHeight();
    public abstract Plane[] getPlanes();

    @Override
    public abstract void close();
}
