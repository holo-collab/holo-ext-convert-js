package android.media;

import android.os.Handler;
import android.view.Surface;

/** Minimal ImageReader stand-in for offscreen WebView capture helpers. */
public class ImageReader implements AutoCloseable {
    public interface OnImageAvailableListener {
        void onImageAvailable(ImageReader reader);
    }

    private final Surface surface = new Surface();

    private ImageReader() {}

    public static ImageReader newInstance(int width, int height, int format, int maxImages) {
        return new ImageReader();
    }

    public Surface getSurface() { return surface; }
    public Image acquireLatestImage() { return null; }
    public void setOnImageAvailableListener(OnImageAvailableListener listener, Handler handler) {}

    @Override
    public void close() {}
}
