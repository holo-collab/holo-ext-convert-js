package android.graphics.pdf;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.ParcelFileDescriptor;
import java.io.IOException;

/** Minimal PdfRenderer stand-in: fails explicitly if invoked at runtime while allowing extensions that reference it to compile. */
public final class PdfRenderer implements AutoCloseable {
    public static final class Page implements AutoCloseable {
        public static final int RENDER_MODE_FOR_DISPLAY = 1;
        public static final int RENDER_MODE_FOR_PRINT = 2;

        private Page() {}

        public int getWidth() { return 0; }
        public int getHeight() { return 0; }
        public void render(Bitmap destination, Rect destClip, Matrix transform, int renderMode) {}

        @Override
        public void close() {}
    }

    public PdfRenderer(ParcelFileDescriptor input) throws IOException {
        throw new IOException("PDF rendering is not available in a module");
    }

    public int getPageCount() { return 0; }
    public Page openPage(int index) { return new Page(); }

    @Override
    public void close() {}
}
