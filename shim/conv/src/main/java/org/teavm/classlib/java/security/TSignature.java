package org.teavm.classlib.java.security;

/** Signature naming stand-in: getInstance loads cleanly; signing fails clearly with SignatureException. */
public class TSignature {
    private final String algorithm;

    private TSignature(String algorithm) { this.algorithm = algorithm; }

    public static TSignature getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        if (algorithm == null) throw new java.security.NoSuchAlgorithmException("no algorithm");
        return new TSignature(algorithm);
    }

    public static TSignature getInstance(String algorithm, String provider) throws java.security.NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return algorithm; }
    public final void initSign(java.security.PrivateKey privateKey) throws java.security.InvalidKeyException {
        throw new java.security.InvalidKeyException("Signature (" + algorithm + ") is not available in a module");
    }
    public final void update(byte[] data) throws TSignatureException {
        throw new TSignatureException("Signature (" + algorithm + ") is not available in a module");
    }
    public final void update(byte[] data, int off, int len) throws TSignatureException {
        throw new TSignatureException("Signature (" + algorithm + ") is not available in a module");
    }
    public final byte[] sign() throws TSignatureException {
        throw new TSignatureException("Signature (" + algorithm + ") is not available in a module");
    }
}
