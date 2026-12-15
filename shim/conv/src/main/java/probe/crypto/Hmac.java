package probe.crypto;

/** HMAC (RFC 2104) over any Digest. */
public final class Hmac {
    private final Digest inner;
    private final Digest outer;
    private byte[] ipad;
    private byte[] opad;

    private Hmac(Digest inner, Digest outer) {
        this.inner = inner;
        this.outer = outer;
    }

    /** "HmacSHA256", "HmacMD5" ... or null. */
    public static Hmac forName(String alg) {
        String a = alg.toUpperCase(java.util.Locale.ROOT);
        if (!a.startsWith("HMAC")) return null;
        Digest i = Digest.forName(a.substring(4));
        return i == null ? null : new Hmac(i, Digest.forName(a.substring(4)));
    }

    public int length() { return inner.length(); }

    public void init(byte[] key) {
        int bs = inner.blockSize();
        if (key.length > bs) {
            Digest d = Digest.forName(inner.name());
            d.update(key);
            key = d.digest();
        }
        ipad = new byte[bs];
        opad = new byte[bs];
        for (int i = 0; i < bs; i++) {
            byte k = i < key.length ? key[i] : 0;
            ipad[i] = (byte) (k ^ 0x36);
            opad[i] = (byte) (k ^ 0x5c);
        }
        reset();
    }

    public void reset() {
        inner.reset();
        inner.update(ipad);
    }

    public void update(byte[] d, int off, int len) { inner.update(d, off, len); }

    public void update(byte b) { inner.update(b); }

    public byte[] doFinal() {
        byte[] h = inner.digest();
        outer.reset();
        outer.update(opad);
        outer.update(h);
        byte[] r = outer.digest();
        reset();
        return r;
    }
}
