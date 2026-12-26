package probe;

import java.io.ByteArrayInputStream;

/** Zero-copy view over a response buffer slice so NativeJsoup can parse raw bytes without copying. */
public final class FastByteInputStream extends ByteArrayInputStream {
    public final byte[] rawBuf;
    public final int rawOff;
    public final int rawLen;

    public FastByteInputStream(byte[] buf, int off, int len) {
        super(buf, off, len);
        this.rawBuf = buf;
        this.rawOff = off;
        this.rawLen = len;
    }

    public int currentPos() {
        return this.pos;
    }

    public int remainingLen() {
        return this.count - this.pos;
    }
}
