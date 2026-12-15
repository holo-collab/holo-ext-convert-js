package org.teavm.classlib.javax.crypto.spec;

public class TSecretKeySpec implements java.security.spec.KeySpec, javax.crypto.SecretKey {
    private final byte[] key;
    private final String algorithm;

    public TSecretKeySpec(byte[] key, String algorithm) {
        if (key == null || algorithm == null) throw new IllegalArgumentException("Missing argument");
        if (key.length == 0) throw new IllegalArgumentException("Empty key");
        this.key = key.clone();
        this.algorithm = algorithm;
    }

    public TSecretKeySpec(byte[] key, int offset, int len, String algorithm) {
        if (key == null || algorithm == null) throw new IllegalArgumentException("Missing argument");
        if (key.length == 0 || len <= 0 || offset < 0 || offset + len > key.length) throw new IllegalArgumentException("Invalid offset/length combination");
        this.key = java.util.Arrays.copyOfRange(key, offset, offset + len);
        this.algorithm = algorithm;
    }

    @Override public String getAlgorithm() { return algorithm; }
    @Override public String getFormat() { return "RAW"; }
    @Override public byte[] getEncoded() { return key.clone(); }
    @Override public int hashCode() { return java.util.Arrays.hashCode(key) ^ algorithm.toLowerCase().hashCode(); }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof javax.crypto.SecretKey)) return false;
        javax.crypto.SecretKey k = (javax.crypto.SecretKey) o;
        return algorithm.equalsIgnoreCase(k.getAlgorithm()) && java.util.Arrays.equals(key, k.getEncoded());
    }
}
