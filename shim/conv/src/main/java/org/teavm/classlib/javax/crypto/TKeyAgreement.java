package org.teavm.classlib.javax.crypto;

import java.security.InvalidKeyException;
import java.security.Key;
import java.security.NoSuchAlgorithmException;

/** Minimal KeyAgreement stand-in: loads cleanly, fails with a clear message if generateSecret() is called at runtime. */
public class TKeyAgreement {
    private final String algorithm;

    private TKeyAgreement(String algorithm) {
        this.algorithm = algorithm;
    }

    public static TKeyAgreement getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (algorithm == null) throw new NoSuchAlgorithmException("null algorithm");
        return new TKeyAgreement(algorithm);
    }

    public static TKeyAgreement getInstance(String algorithm, String provider) throws NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return algorithm; }
    public final void init(Key key) throws InvalidKeyException {}
    public final Key doPhase(Key key, boolean lastPhase) throws InvalidKeyException { return null; }

    public final byte[] generateSecret() {
        throw new IllegalStateException("KeyAgreement (" + algorithm + ") is not available in a module");
    }
}
