package org.teavm.classlib.javax.crypto.spec;

public class TIvParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    private final byte[] iv;

    public TIvParameterSpec(byte[] iv) {
        if (iv == null) throw new NullPointerException("IV missing");
        this.iv = iv.clone();
    }

    public TIvParameterSpec(byte[] iv, int offset, int len) {
        if (iv == null) throw new IllegalArgumentException("IV missing");
        if (offset < 0 || len < 0 || iv.length - offset < len) throw new IllegalArgumentException("IV buffer too short for given offset/length combination");
        this.iv = java.util.Arrays.copyOfRange(iv, offset, offset + len);
    }

    public byte[] getIV() { return iv.clone(); }
}
