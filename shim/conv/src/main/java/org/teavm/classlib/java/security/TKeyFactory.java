package org.teavm.classlib.java.security;

import java.math.BigInteger;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.security.spec.X509EncodedKeySpec;
import org.teavm.classlib.java.security.interfaces.TECPublicKey;

/** Minimal KeyFactory stand-in supporting ECPublicKeySpec and X509EncodedKeySpec public key construction. */
public class TKeyFactory {
    private final String algorithm;

    private TKeyFactory(String algorithm) {
        this.algorithm = algorithm;
    }

    public static TKeyFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (algorithm == null) throw new NoSuchAlgorithmException("null algorithm");
        return new TKeyFactory(algorithm);
    }

    public static TKeyFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return algorithm; }

    public final PublicKey generatePublic(KeySpec keySpec) throws InvalidKeySpecException {
        if (keySpec instanceof ECPublicKeySpec) {
            ECPublicKeySpec ec = (ECPublicKeySpec) keySpec;
            return (PublicKey) (Object) new StubEcPublicKey(algorithm, ec.getW(), ec.getParams(), null);
        }
        if (keySpec instanceof X509EncodedKeySpec) {
            byte[] enc = ((X509EncodedKeySpec) keySpec).getEncoded();
            ECPoint w = ECPoint.POINT_INFINITY;
            if (enc.length >= 65 && enc[enc.length - 65] == 0x04) {
                byte[] xb = new byte[32];
                byte[] yb = new byte[32];
                System.arraycopy(enc, enc.length - 64, xb, 0, 32);
                System.arraycopy(enc, enc.length - 32, yb, 0, 32);
                w = new ECPoint(new BigInteger(1, xb), new BigInteger(1, yb));
            }
            return (PublicKey) (Object) new StubEcPublicKey(algorithm, w, TAlgorithmParameters.p256Spec(), enc);
        }
        throw new InvalidKeySpecException("unsupported KeySpec: " + (keySpec == null ? "null" : keySpec.getClass().getName()));
    }

    private static final class StubEcPublicKey implements TECPublicKey {
        private final String alg;
        private final ECPoint w;
        private final ECParameterSpec params;
        private final byte[] encoded;

        StubEcPublicKey(String alg, ECPoint w, ECParameterSpec params, byte[] encoded) {
            this.alg = alg;
            this.w = w;
            this.params = params;
            this.encoded = encoded == null ? new byte[0] : encoded.clone();
        }

        @Override public String getAlgorithm() { return alg; }
        @Override public String getFormat() { return "X.509"; }
        @Override public byte[] getEncoded() { return encoded.clone(); }
        @Override public ECPoint getW() { return w; }
        @Override public ECParameterSpec getParams() { return params; }
    }
}
