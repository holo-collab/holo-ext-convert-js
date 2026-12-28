package android.util;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Android Base64InputStream stand-in backed by android.util.Base64. */
public class Base64InputStream extends FilterInputStream {
    private final int flags;
    private final boolean encode;
    private byte[] buffer;
    private int pos;

    public Base64InputStream(InputStream in, int flags) {
        this(in, flags, false);
    }

    public Base64InputStream(InputStream in, int flags, boolean encode) {
        super(in);
        this.flags = flags;
        this.encode = encode;
    }

    private void ensureLoaded() throws IOException {
        if (buffer != null) return;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] tmp = new byte[8192];
        int n;
        while ((n = in.read(tmp)) != -1) {
            baos.write(tmp, 0, n);
        }
        byte[] raw = baos.toByteArray();
        buffer = encode ? Base64.encode(raw, flags) : Base64.decode(raw, flags);
        pos = 0;
    }

    @Override
    public int read() throws IOException {
        ensureLoaded();
        if (pos >= buffer.length) return -1;
        return buffer[pos++] & 0xff;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        if (len == 0) return 0;
        ensureLoaded();
        if (pos >= buffer.length) return -1;
        int take = Math.min(len, buffer.length - pos);
        System.arraycopy(buffer, pos, b, off, take);
        pos += take;
        return take;
    }

    @Override
    public int available() throws IOException {
        ensureLoaded();
        return buffer.length - pos;
    }

    @Override
    public boolean markSupported() {
        return false;
    }

    @Override
    public void close() throws IOException {
        if ((flags & Base64.NO_CLOSE) == 0) {
            super.close();
        }
    }
}
