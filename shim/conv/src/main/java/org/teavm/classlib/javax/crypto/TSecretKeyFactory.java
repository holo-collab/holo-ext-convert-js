package org.teavm.classlib.javax.crypto;

import java.nio.charset.StandardCharsets;

/** javax.crypto.SecretKeyFactory for the module: PBKDF2WithHmacSHA1, SHA224, SHA256, SHA384 and SHA512 (PBEKeySpec). */
public class TSecretKeyFactory {
    private final String alg;
    private final String prf;

    private TSecretKeyFactory(String alg, String prf) {
        this.alg = alg;
        this.prf = prf;
    }

    public static TSecretKeyFactory getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        String a = algorithm == null ? "" : algorithm;
        if (a.regionMatches(true, 0, "PBKDF2WithHmac", 0, 14)) {
            String prf = "Hmac" + a.substring(14);
            if (probe.crypto.Hmac.forName(prf) != null) return new TSecretKeyFactory(algorithm, prf);
        }
        throw new java.security.NoSuchAlgorithmException(algorithm + " SecretKeyFactory not available");
    }

    public static TSecretKeyFactory getInstance(String algorithm, String provider) throws java.security.NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return alg; }

    public final javax.crypto.SecretKey generateSecret(java.security.spec.KeySpec spec) throws java.security.spec.InvalidKeySpecException {
        if (!(spec instanceof javax.crypto.spec.PBEKeySpec)) throw new java.security.spec.InvalidKeySpecException("Invalid key spec");
        javax.crypto.spec.PBEKeySpec p = (javax.crypto.spec.PBEKeySpec) spec;
        if (p.getSalt() == null || p.getKeyLength() <= 0) throw new java.security.spec.InvalidKeySpecException("Salt not found");
        if (p.getKeyLength() % 8 != 0) throw new java.security.spec.InvalidKeySpecException("Key length must be a multiple of 8 bits here");
        byte[] pw = new String(p.getPassword()).getBytes(StandardCharsets.UTF_8);
        byte[] k = probe.crypto.Pbkdf2.derive(prf, pw, p.getSalt(), p.getIterationCount(), p.getKeyLength());
        return new javax.crypto.spec.SecretKeySpec(k, alg);
    }
}
