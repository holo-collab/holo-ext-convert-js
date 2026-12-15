package org.teavm.classlib.javax.crypto;

import probe.crypto.AesCipher;

/**
 * javax.crypto.Cipher for the module: AES in ECB, CBC, CTR and GCM, with PKCS5 (= PKCS7) padding or none.
 * Other algorithms (RSA, DES ...) are reported as not available.
 */
public class TCipher {
    public static final int ENCRYPT_MODE = 1;
    public static final int DECRYPT_MODE = 2;
    public static final int WRAP_MODE = 3;
    public static final int UNWRAP_MODE = 4;

    private final AesCipher c;
    private final String transformation;
    private boolean ready;
    private boolean encrypting;

    private TCipher(AesCipher c, String transformation) {
        this.c = c;
        this.transformation = transformation;
    }

    public static TCipher getInstance(String transformation) throws java.security.NoSuchAlgorithmException, javax.crypto.NoSuchPaddingException {
        AesCipher c = transformation == null ? null : AesCipher.forTransformation(transformation);
        if (c == null) throw new java.security.NoSuchAlgorithmException("Cannot find any provider supporting " + transformation);
        return new TCipher(c, transformation);
    }

    public static TCipher getInstance(String transformation, String provider) throws java.security.NoSuchAlgorithmException, javax.crypto.NoSuchPaddingException {
        return getInstance(transformation);
    }

    public final String getAlgorithm() { return transformation; }
    public final int getBlockSize() { return 16; }
    public final byte[] getIV() { return c.iv(); }

    public final int getOutputSize(int inputLen) { return inputLen + 32; }

    public final void init(int opmode, java.security.Key key) throws java.security.InvalidKeyException {
        try {
            init(opmode, key, (java.security.spec.AlgorithmParameterSpec) null);
        } catch (java.security.InvalidAlgorithmParameterException e) {
            throw new java.security.InvalidKeyException(e.getMessage());
        }
    }

    /** The SecureRandom argument is ignored (the module's own class: see probe.holo.java.security.SecureRandom). */
    public final void init(int opmode, java.security.Key key, probe.holo.java.security.SecureRandom random) throws java.security.InvalidKeyException {
        init(opmode, key);
    }

    public final void init(int opmode, java.security.Key key, java.security.spec.AlgorithmParameterSpec params, probe.holo.java.security.SecureRandom random)
            throws java.security.InvalidKeyException, java.security.InvalidAlgorithmParameterException {
        init(opmode, key, params);
    }

    public final void init(int opmode, java.security.Key key, java.security.spec.AlgorithmParameterSpec params)
            throws java.security.InvalidKeyException, java.security.InvalidAlgorithmParameterException {
        if (opmode != ENCRYPT_MODE && opmode != DECRYPT_MODE) throw new IllegalArgumentException("Only ENCRYPT_MODE and DECRYPT_MODE are supported");
        byte[] k = key == null ? null : key.getEncoded();
        if (k == null) throw new java.security.InvalidKeyException("No installed provider supports this key: (null)");
        if (k.length != 16 && k.length != 24 && k.length != 32) throw new java.security.InvalidKeyException("Invalid AES key length: " + k.length + " bytes");
        byte[] iv = null;
        int tagBits = 128;
        if (params instanceof javax.crypto.spec.GCMParameterSpec) {
            iv = ((javax.crypto.spec.GCMParameterSpec) params).getIV();
            tagBits = ((javax.crypto.spec.GCMParameterSpec) params).getTLen();
        } else if (params instanceof javax.crypto.spec.IvParameterSpec) {
            iv = ((javax.crypto.spec.IvParameterSpec) params).getIV();
        } else if (params != null) {
            throw new java.security.InvalidAlgorithmParameterException("Unsupported parameter: " + params);
        }
        try {
            c.init(opmode == ENCRYPT_MODE, k, iv, tagBits);
        } catch (IllegalArgumentException e) {
            throw new java.security.InvalidAlgorithmParameterException(e.getMessage());
        }
        encrypting = opmode == ENCRYPT_MODE;
        ready = true;
    }

    private void need() { if (!ready) throw new IllegalStateException("Cipher not initialized"); }

    public final void updateAAD(byte[] aad) { need(); c.updateAAD(aad, 0, aad.length); }
    public final void updateAAD(byte[] aad, int off, int len) { need(); c.updateAAD(aad, off, len); }

    public final byte[] update(byte[] in) { need(); return c.update(in, 0, in.length); }
    public final byte[] update(byte[] in, int off, int len) { need(); return c.update(in, off, len); }

    /** Into the caller's array: what update() hands back is copied to [out] at [outOff]. Returns the number of bytes
     *  written. (As the JDK says, a too small [out] is a ShortBufferException; here the input is already taken by then.) */
    public final int update(byte[] in, int off, int len, byte[] out) throws javax.crypto.ShortBufferException { return update(in, off, len, out, 0); }

    public final int update(byte[] in, int off, int len, byte[] out, int outOff) throws javax.crypto.ShortBufferException {
        return put(update(in, off, len), out, outOff);
    }

    public final int doFinal(byte[] out, int outOff) throws javax.crypto.ShortBufferException, javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        return put(doFinal(new byte[0], 0, 0), out, outOff);
    }

    public final int doFinal(byte[] in, int off, int len, byte[] out) throws javax.crypto.ShortBufferException, javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        return doFinal(in, off, len, out, 0);
    }

    public final int doFinal(byte[] in, int off, int len, byte[] out, int outOff) throws javax.crypto.ShortBufferException, javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        return put(doFinal(in, off, len), out, outOff);
    }

    private static int put(byte[] result, byte[] out, int outOff) throws javax.crypto.ShortBufferException {
        if (result == null) return 0;
        if (out == null || outOff < 0 || out.length - outOff < result.length) throw new javax.crypto.ShortBufferException("Output buffer too short: need " + result.length + " bytes");
        System.arraycopy(result, 0, out, outOff, result.length);
        return result.length;
    }

    public final byte[] doFinal() throws javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        return doFinal(new byte[0], 0, 0);
    }

    public final byte[] doFinal(byte[] in) throws javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        return doFinal(in, 0, in.length);
    }

    public final byte[] doFinal(byte[] in, int off, int len) throws javax.crypto.IllegalBlockSizeException, javax.crypto.BadPaddingException {
        need();
        try {
            return c.doFinal(in, off, len);
        } catch (AesCipher.Failure f) {
            if (f.kind.equals("block")) throw new javax.crypto.IllegalBlockSizeException(f.getMessage());
            if (f.kind.equals("tag")) throw new javax.crypto.AEADBadTagException(f.getMessage());
            throw new javax.crypto.BadPaddingException(f.getMessage());
        }
    }
}
