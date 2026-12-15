package android.graphics;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import probe.Host;

/** Host-backed image decoding into ARGB Bitmap handles via {@code holo.img}. */
public class BitmapFactory {
    public static class Options {
        public boolean inMutable;
        public boolean inJustDecodeBounds;
        public int inSampleSize = 1;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888;
        public int outWidth;
        public int outHeight;
        public String outMimeType;
    }

    public static Bitmap decodeStream(InputStream is) { return decodeStream(is, null, null); }

    public static Bitmap decodeStream(InputStream is, Rect outPadding, Options opts) {
        if (is == null) return null;
        try {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] tmp = new byte[8192];
            int n;
            while ((n = is.read(tmp)) != -1) buf.write(tmp, 0, n);
            byte[] bytes = buf.toByteArray();
            return decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) {
        return decodeByteArray(data, offset, length, null);
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        if (data == null || offset < 0 || length <= 0 || offset + length > data.length) return null;
        byte[] req = new byte[1 + length];
        req[0] = (byte) Bitmap.OP_DECODE;
        System.arraycopy(data, offset, req, 1, length);
        byte[] resp;
        try {
            resp = Host.img(req);
        } catch (RuntimeException e) {
            String msg = e.getMessage();
            if (msg != null && (msg.contains("memory limit") || msg.contains("too many"))) throw e;
            return null;
        }
        int id = Bitmap.getInt(resp, 0);
        int w = Bitmap.getInt(resp, 4);
        int h = Bitmap.getInt(resp, 8);
        if (opts != null) {
            opts.outWidth = w;
            opts.outHeight = h;
            opts.outMimeType = guessMime(data, offset, length);
        }
        Bitmap.Config cfg = opts != null && opts.inPreferredConfig != null ? opts.inPreferredConfig : Bitmap.Config.ARGB_8888;
        return Bitmap.fromHost(id, w, h, cfg);
    }

    private static String guessMime(byte[] b, int off, int len) {
        if (len >= 2 && (b[off] & 0xff) == 0xff && (b[off + 1] & 0xff) == 0xd8) return "image/jpeg";
        if (len >= 4 && (b[off] & 0xff) == 0x89 && b[off + 1] == 'P' && b[off + 2] == 'N' && b[off + 3] == 'G') return "image/png";
        if (len >= 12 && b[off] == 'R' && b[off + 1] == 'I' && b[off + 2] == 'F' && b[off + 3] == 'F'
                && b[off + 8] == 'W' && b[off + 9] == 'E' && b[off + 10] == 'B' && b[off + 11] == 'P') return "image/webp";
        return null;
    }
}
