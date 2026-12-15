package org.teavm.classlib.javax.crypto;

import probe.crypto.Hmac;

/** javax.crypto.Mac for the module: HmacMD5, HmacSHA1, HmacSHA224/256/384/512 in plain code. */
public class TMac {
    private final Hmac h;
    private final String alg;
    private boolean ready;

    private TMac(Hmac h, String alg) {
        this.h = h;
        this.alg = alg;
    }

    public static TMac getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        Hmac h = algorithm == null ? null : Hmac.forName(algorithm);
        if (h == null) throw new java.security.NoSuchAlgorithmException("Algorithm " + algorithm + " not available");
        return new TMac(h, algorithm);
    }

    public static TMac getInstance(String algorithm, String provider) throws java.security.NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return alg; }
    public final int getMacLength() { return h.length(); }

    public final void init(java.security.Key key) throws java.security.InvalidKeyException {
        byte[] k = key == null ? null : key.getEncoded();
        if (k == null) throw new java.security.InvalidKeyException("Missing key data");
        h.init(k);
        ready = true;
    }

    public final void init(java.security.Key key, java.security.spec.AlgorithmParameterSpec params)
            throws java.security.InvalidKeyException, java.security.InvalidAlgorithmParameterException {
        if (params != null) throw new java.security.InvalidAlgorithmParameterException("HMAC does not use parameters");
        init(key);
    }

    private void need() { if (!ready) throw new IllegalStateException("MAC not initialized"); }

    public final void update(byte b) { need(); h.update(b); }
    public final void update(byte[] in) { need(); h.update(in, 0, in.length); }
    public final void update(byte[] in, int off, int len) { need(); h.update(in, off, len); }

    public final void update(java.nio.ByteBuffer buf) {
        need();
        byte[] t = new byte[buf.remaining()];
        buf.get(t);
        h.update(t, 0, t.length);
    }

    public final byte[] doFinal() { need(); return h.doFinal(); }

    public final byte[] doFinal(byte[] in) {
        need();
        h.update(in, 0, in.length);
        return h.doFinal();
    }

    public final void doFinal(byte[] out, int off) throws javax.crypto.ShortBufferException {
        need();
        byte[] r = h.doFinal();
        if (out == null || out.length - off < r.length) throw new javax.crypto.ShortBufferException("Cannot store MAC in output buffer");
        System.arraycopy(r, 0, out, off, r.length);
    }

    public final void reset() { if (ready) h.reset(); }
}
