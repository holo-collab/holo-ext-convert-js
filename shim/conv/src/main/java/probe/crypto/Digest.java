package probe.crypto;

/**
 * Hash functions in plain Java (MD5, SHA-1, SHA-224/256, SHA-384/512): the module has no JDK providers.
 * Block-by-block, written for clarity; checked against the standard test vectors (tests/selftest).
 */
public abstract class Digest {
    private final String name;
    private final int block;
    private final int lenBytes;
    private final int outLen;
    private final boolean littleEndianLength;
    private final byte[] buf;
    private int fill;
    private long count;

    Digest(String name, int block, int outLen, boolean littleEndianLength) {
        this.name = name;
        this.block = block;
        this.outLen = outLen;
        this.lenBytes = block == 128 ? 16 : 8;
        this.littleEndianLength = littleEndianLength;
        this.buf = new byte[block];
    }

    /** Digest for a Java algorithm name ("MD5", "SHA-256", "SHA1" ...), or null. */
    public static Digest forName(String alg) {
        switch (alg.toUpperCase(java.util.Locale.ROOT)) {
            case "MD5": return new Md5();
            case "SHA-1": case "SHA1": case "SHA": return new Sha1();
            case "SHA-224": case "SHA224": return new Sha256(true);
            case "SHA-256": case "SHA256": return new Sha256(false);
            case "SHA-384": case "SHA384": return new Sha512(true);
            case "SHA-512": case "SHA512": return new Sha512(false);
            default: return null;
        }
    }

    public final String name() { return name; }
    public final int length() { return outLen; }
    public final int blockSize() { return block; }

    abstract void init();
    abstract void compress(byte[] b, int off);
    abstract byte[] output();

    public final void reset() {
        fill = 0;
        count = 0;
        init();
    }

    public final void update(byte b) {
        buf[fill++] = b;
        count++;
        if (fill == block) {
            compress(buf, 0);
            fill = 0;
        }
    }

    public final void update(byte[] d, int off, int len) {
        count += len;
        while (len > 0) {
            if (fill == 0 && len >= block) {
                compress(d, off);
                off += block;
                len -= block;
                continue;
            }
            int k = Math.min(block - fill, len);
            System.arraycopy(d, off, buf, fill, k);
            fill += k;
            off += k;
            len -= k;
            if (fill == block) {
                compress(buf, 0);
                fill = 0;
            }
        }
    }

    public final void update(byte[] d) { update(d, 0, d.length); }

    /** Finishes the hash and starts over (like MessageDigest.digest). */
    public final byte[] digest() {
        long bits = count << 3;
        int total = fill + 1;
        while (total % block != block - lenBytes) total++;
        total += lenBytes;
        byte[] t = new byte[total];
        System.arraycopy(buf, 0, t, 0, fill);
        t[fill] = (byte) 0x80;
        for (int i = 0; i < 8; i++) {
            byte v = (byte) (bits >>> (8 * i));
            if (littleEndianLength) t[total - lenBytes + i] = v;
            else t[total - 1 - i] = v;
        }
        for (int off = 0; off < total; off += block) compress(t, off);
        byte[] out = output();
        reset();
        return out;
    }

    static int be32(byte[] b, int o) { return (b[o] & 255) << 24 | (b[o + 1] & 255) << 16 | (b[o + 2] & 255) << 8 | (b[o + 3] & 255); }
    static int le32(byte[] b, int o) { return (b[o + 3] & 255) << 24 | (b[o + 2] & 255) << 16 | (b[o + 1] & 255) << 8 | (b[o] & 255); }
    static long be64(byte[] b, int o) { return (long) be32(b, o) << 32 | (be32(b, o + 4) & 0xffffffffL); }
    static void putBe32(byte[] b, int o, int v) { b[o] = (byte) (v >>> 24); b[o + 1] = (byte) (v >>> 16); b[o + 2] = (byte) (v >>> 8); b[o + 3] = (byte) v; }
    static void putLe32(byte[] b, int o, int v) { b[o + 3] = (byte) (v >>> 24); b[o + 2] = (byte) (v >>> 16); b[o + 1] = (byte) (v >>> 8); b[o] = (byte) v; }
    static void putBe64(byte[] b, int o, long v) { putBe32(b, o, (int) (v >>> 32)); putBe32(b, o + 4, (int) v); }
}
