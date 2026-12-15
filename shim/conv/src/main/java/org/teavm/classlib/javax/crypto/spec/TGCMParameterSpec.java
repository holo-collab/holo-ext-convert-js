package org.teavm.classlib.javax.crypto.spec;

public class TGCMParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    private final int tLen;
    private final byte[] iv;

    public TGCMParameterSpec(int tLen, byte[] src) {
        if (tLen < 0) throw new IllegalArgumentException("Length argument is negative");
        if (src == null) throw new IllegalArgumentException("src array is null");
        this.tLen = tLen;
        this.iv = src.clone();
    }

    public TGCMParameterSpec(int tLen, byte[] src, int offset, int len) {
        if (tLen < 0) throw new IllegalArgumentException("Length argument is negative");
        if (src == null) throw new IllegalArgumentException("src array is null");
        if (offset < 0 || len < 0 || src.length - offset < len) throw new IllegalArgumentException("Invalid buffer arguments");
        this.tLen = tLen;
        this.iv = java.util.Arrays.copyOfRange(src, offset, offset + len);
    }

    public int getTLen() { return tLen; }
    public byte[] getIV() { return iv.clone(); }
}
