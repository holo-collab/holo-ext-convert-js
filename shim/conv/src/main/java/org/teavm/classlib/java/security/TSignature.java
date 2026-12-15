package org.teavm.classlib.java.security;

/** Signature for a module: SHA256withECDSA with a P-256 key made in the module works (see probe.holo.ec.P256); any
 *  other algorithm or key loads cleanly by name, and signing with it fails clearly with SignatureException. */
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

    private java.security.PrivateKey signKey;
    private java.security.PublicKey verifyKey;
    private final java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();

    private boolean ecdsa() { return "SHA256withECDSA".equalsIgnoreCase(algorithm); }
    private String unavailable() { return "Signature (" + algorithm + ") is not available in a module"; }

    public final String getAlgorithm() { return algorithm; }
    public final void initSign(java.security.PrivateKey privateKey) throws java.security.InvalidKeyException {
        if (!ecdsa() || !(privateKey instanceof probe.holo.ec.EcKeys.Private)) throw new java.security.InvalidKeyException(unavailable());
        signKey = privateKey; verifyKey = null; data.reset();
    }
    public final void initVerify(java.security.PublicKey publicKey) throws java.security.InvalidKeyException {
        if (!ecdsa() || !(publicKey instanceof probe.holo.ec.EcKeys.Public)) throw new java.security.InvalidKeyException(unavailable());
        verifyKey = publicKey; signKey = null; data.reset();
    }
    private void ready() throws TSignatureException {
        if (signKey == null && verifyKey == null) throw new TSignatureException(ecdsa() ? "Signature not initialized" : unavailable());
    }
    public final void update(byte b) throws TSignatureException { ready(); data.write(b); }
    public final void update(byte[] bytes) throws TSignatureException { ready(); data.write(bytes, 0, bytes.length); }
    public final void update(byte[] bytes, int off, int len) throws TSignatureException { ready(); data.write(bytes, off, len); }
    public final byte[] sign() throws TSignatureException {
        if (signKey == null) throw new TSignatureException(ecdsa() ? "Signature not initialized for signing" : unavailable());
        byte[] k = new byte[48];
        new probe.holo.java.security.SecureRandom().nextBytes(k);
        byte[] out = probe.holo.ec.EcKeys.sign(signKey, data.toByteArray(), k);
        data.reset();
        return out;
    }
    public final boolean verify(byte[] signature) throws TSignatureException {
        if (verifyKey == null) throw new TSignatureException(ecdsa() ? "Signature not initialized for verifying" : unavailable());
        boolean ok = probe.holo.ec.EcKeys.verify(verifyKey, data.toByteArray(), signature);
        data.reset();
        return ok;
    }
}
