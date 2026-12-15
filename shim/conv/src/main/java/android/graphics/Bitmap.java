package android.graphics;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import probe.Host;

/**
 * Bitmap backed by host-side ARGB_8888 pixel buffers via {@code holo.img} (or JvmHost in --jvm checks).
 * Keeping full-resolution page images outside the WASM heap lets tile-unscrambling interceptors decode,
 * crop, blit, and re-encode high-resolution pages within the module's 32 MB memory limit.
 */
public final class Bitmap {
    public enum Config {
        ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS
    }

    static final int OP_DECODE = 1;
    static final int OP_CREATE = 2;
    static final int OP_CROP = 3;
    static final int OP_BLIT_BATCH = 4;
    static final int OP_ERASE = 5;
    static final int OP_ENCODE = 6;
    static final int OP_FREE = 7;
    static final int OP_GET_PIXELS = 8;
    static final int OP_SET_PIXELS = 9;

    final int handle;
    private final int width;
    private final int height;
    private final Config config;
    private boolean recycled;
    Canvas pendingCanvas;

    private Bitmap(int handle, int width, int height, Config config) {
        this.handle = handle;
        this.width = width;
        this.height = height;
        this.config = config == null ? Config.ARGB_8888 : config;
    }

    static Bitmap fromHost(int handle, int width, int height, Config config) {
        return new Bitmap(handle, width, height, config);
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        byte[] req = new byte[13];
        req[0] = (byte) OP_CREATE;
        putInt(req, 1, width);
        putInt(req, 5, height);
        putInt(req, 9, 0);
        byte[] resp = Host.img(req);
        return new Bitmap(getInt(resp, 0), getInt(resp, 4), getInt(resp, 8), config);
    }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) {
        Bitmap out = createBitmap(width, height, config);
        if (colors != null && colors.length > 0) {
            int copyLen = Math.min(colors.length, width * height);
            if (copyLen == width * height) {
                out.setPixels(colors, 0, width, 0, 0, width, height);
            } else {
                int[] full = new int[width * height];
                System.arraycopy(colors, 0, full, 0, copyLen);
                out.setPixels(full, 0, width, 0, 0, width, height);
            }
        }
        return out;
    }

    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height) {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        source.requireLive();
        source.flush();
        byte[] req = new byte[21];
        req[0] = (byte) OP_CROP;
        putInt(req, 1, source.handle);
        putInt(req, 5, x);
        putInt(req, 9, y);
        putInt(req, 13, width);
        putInt(req, 17, height);
        byte[] resp = Host.img(req);
        return new Bitmap(getInt(resp, 0), getInt(resp, 4), getInt(resp, 8), source.config);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Config getConfig() { return config; }
    public boolean isRecycled() { return recycled; }

    void requireLive() {
        if (recycled) throw new IllegalStateException("Bitmap is recycled");
    }

    void flush() {
        if (!recycled && pendingCanvas != null) pendingCanvas.flush();
    }

    public void eraseColor(int color) {
        if (recycled) return;
        if (pendingCanvas != null) pendingCanvas.clearOps();
        byte[] req = new byte[9];
        req[0] = (byte) OP_ERASE;
        putInt(req, 1, handle);
        putInt(req, 5, color);
        Host.img(req);
    }

    public void getPixels(int[] out, int offset, int stride, int x, int y, int w, int h) {
        requireLive();
        if (w <= 0 || h <= 0) return;
        flush();
        byte[] req = new byte[21];
        req[0] = (byte) OP_GET_PIXELS;
        putInt(req, 1, handle);
        putInt(req, 5, x);
        putInt(req, 9, y);
        putInt(req, 13, w);
        putInt(req, 17, h);
        byte[] resp = Host.img(req);
        for (int row = 0; row < h; row++) {
            int dstRow = offset + row * stride;
            int srcRow = row * w * 4;
            for (int col = 0; col < w; col++) {
                out[dstRow + col] = getInt(resp, srcRow + col * 4);
            }
        }
    }

    public void setPixels(int[] in, int offset, int stride, int x, int y, int w, int h) {
        requireLive();
        if (w <= 0 || h <= 0) return;
        flush();
        byte[] req = new byte[21 + w * h * 4];
        req[0] = (byte) OP_SET_PIXELS;
        putInt(req, 1, handle);
        putInt(req, 5, x);
        putInt(req, 9, y);
        putInt(req, 13, w);
        putInt(req, 17, h);
        for (int row = 0; row < h; row++) {
            int srcRow = offset + row * stride;
            int dstRow = 21 + row * w * 4;
            for (int col = 0; col < w; col++) {
                putInt(req, dstRow + col * 4, in[srcRow + col]);
            }
        }
        Host.img(req);
    }

    public void copyPixelsFromBuffer(Buffer src) {
        requireLive();
        int[] buf = new int[width * height];
        if (src instanceof IntBuffer) {
            IntBuffer ib = (IntBuffer) src;
            int n = Math.min(buf.length, ib.remaining());
            ib.get(buf, 0, n);
        } else if (src instanceof ByteBuffer) {
            ByteBuffer bb = (ByteBuffer) src;
            int n = Math.min(buf.length, bb.remaining() / 4);
            for (int i = 0; i < n; i++) buf[i] = bb.getInt();
        }
        setPixels(buf, 0, width, 0, 0, width, height);
    }

    public Bitmap copy(Config config, boolean isMutable) {
        requireLive();
        Bitmap cropped = createBitmap(this, 0, 0, width, height);
        return config == cropped.config ? cropped : new Bitmap(cropped.handle, width, height, config);
    }

    public void recycle() {
        if (recycled) return;
        Canvas.flushPending();
        recycled = true;
        if (pendingCanvas != null) {
            pendingCanvas.clearOps();
            pendingCanvas = null;
        }
        byte[] req = new byte[5];
        req[0] = (byte) OP_FREE;
        putInt(req, 1, handle);
        try { Host.img(req); } catch (RuntimeException ignored) {}
    }

    public boolean compress(CompressFormat format, int quality, OutputStream stream) {
        requireLive();
        if (format == null || stream == null) return false;
        flush();
        int fmt;
        switch (format) {
            case JPEG: fmt = 0; break;
            case PNG: fmt = 1; break;
            default: fmt = 2; break;
        }
        int q = Math.max(1, Math.min(100, quality));
        byte[] req = new byte[7];
        req[0] = (byte) OP_ENCODE;
        putInt(req, 1, handle);
        req[5] = (byte) fmt;
        req[6] = (byte) q;
        byte[] encoded = Host.img(req);
        try {
            stream.write(encoded);
            return true;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    static void putInt(byte[] b, int off, int v) {
        b[off] = (byte) (v >>> 24);
        b[off + 1] = (byte) (v >>> 16);
        b[off + 2] = (byte) (v >>> 8);
        b[off + 3] = (byte) v;
    }

    static int getInt(byte[] b, int off) {
        return ((b[off] & 0xff) << 24)
            | ((b[off + 1] & 0xff) << 16)
            | ((b[off + 2] & 0xff) << 8)
            | (b[off + 3] & 0xff);
    }
}
