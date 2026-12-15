package org.teavm.classlib.java.security;

import probe.crypto.Digest;

/** java.security.MessageDigest for the module: MD5, SHA-1, SHA-224, SHA-256, SHA-384, SHA-512 in plain code (probe.crypto). */
public class TMessageDigest {
    private final Digest d;
    private final String alg;

    private TMessageDigest(Digest d, String alg) {
        this.d = d;
        this.alg = alg;
    }

    protected TMessageDigest(String algorithm) {
        this.d = null;
        this.alg = algorithm;
    }

    public static TMessageDigest getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        Digest d = algorithm == null ? null : Digest.forName(algorithm);
        if (d == null) throw new java.security.NoSuchAlgorithmException(algorithm + " MessageDigest not available");
        return new TMessageDigest(d, algorithm);
    }

    public static TMessageDigest getInstance(String algorithm, String provider) throws java.security.NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return alg; }
    public final int getDigestLength() { return engineGetDigestLength(); }
    public final void update(byte b) { engineUpdate(b); }
    public final void update(byte[] in) { if (in != null) engineUpdate(in, 0, in.length); }
    public final void update(byte[] in, int off, int len) { engineUpdate(in, off, len); }
    public final void update(java.nio.ByteBuffer buf) { engineUpdate(buf); }
    public final byte[] digest() { return engineDigest(); }

    public final byte[] digest(byte[] in) {
        if (in != null) engineUpdate(in, 0, in.length);
        return engineDigest();
    }

    public final int digest(byte[] out, int off, int len) throws java.security.DigestException {
        return engineDigest(out, off, len);
    }

    public final void reset() { engineReset(); }

    protected int engineGetDigestLength() {
        return d == null ? 0 : d.length();
    }

    protected void engineUpdate(byte input) {
        if (d != null) d.update(input);
    }

    protected void engineUpdate(byte[] input, int offset, int len) {
        if (d != null && input != null) d.update(input, offset, len);
    }

    protected void engineUpdate(java.nio.ByteBuffer input) {
        if (input == null || !input.hasRemaining()) return;
        byte[] t = new byte[input.remaining()];
        input.get(t);
        engineUpdate(t, 0, t.length);
    }

    protected byte[] engineDigest() {
        return d == null ? new byte[0] : d.digest();
    }

    protected int engineDigest(byte[] buf, int offset, int len) throws java.security.DigestException {
        byte[] r = engineDigest();
        if (len < r.length) throw new java.security.DigestException("Length must be at least " + r.length + " for " + alg + " digests");
        System.arraycopy(r, 0, buf, offset, r.length);
        return r.length;
    }

    protected void engineReset() {
        if (d != null) d.reset();
    }

    public static boolean isEqual(byte[] a, byte[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        int x = 0;
        for (int i = 0; i < a.length; i++) x |= a[i] ^ b[i];
        return x == 0;
    }

    @Override public String toString() { return alg + " Message Digest"; }
}
