package org.teavm.classlib.java.security;

import java.math.BigInteger;
import java.security.NoSuchAlgorithmException;
import java.security.spec.AlgorithmParameterSpec;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.EllipticCurve;
import java.security.spec.InvalidParameterSpecException;

/** Minimal AlgorithmParameters stand-in with NIST P-256 curve support for EC parameter lookups. */
public class TAlgorithmParameters {
    private final String algorithm;
    private AlgorithmParameterSpec paramSpec;

    private TAlgorithmParameters(String algorithm) {
        this.algorithm = algorithm;
    }

    public static TAlgorithmParameters getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (algorithm == null) throw new NoSuchAlgorithmException("null algorithm");
        return new TAlgorithmParameters(algorithm);
    }

    public static TAlgorithmParameters getInstance(String algorithm, String provider) throws NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return algorithm; }

    public final void init(AlgorithmParameterSpec paramSpec) throws InvalidParameterSpecException {
        if (paramSpec instanceof ECGenParameterSpec) {
            String name = ((ECGenParameterSpec) paramSpec).getName();
            if ("secp256r1".equalsIgnoreCase(name) || "prime256v1".equalsIgnoreCase(name) || "P-256".equalsIgnoreCase(name)) {
                this.paramSpec = p256Spec();
                return;
            }
        }
        this.paramSpec = paramSpec;
    }

    @SuppressWarnings("unchecked")
    public final <T extends AlgorithmParameterSpec> T getParameterSpec(Class<T> paramSpecClass) throws InvalidParameterSpecException {
        if (this.paramSpec == null && "EC".equalsIgnoreCase(algorithm)) {
            this.paramSpec = p256Spec();
        }
        if (this.paramSpec == null) throw new InvalidParameterSpecException("not initialized");
        if (paramSpecClass != null && !paramSpecClass.isInstance(this.paramSpec)) {
            throw new InvalidParameterSpecException("incompatible parameter spec");
        }
        return (T) this.paramSpec;
    }

    static ECParameterSpec p256Spec() {
        BigInteger p = new BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16);
        BigInteger a = new BigInteger("ffffffff00000001000000000000000000000000fffffffffffffffffffffffc", 16);
        BigInteger b = new BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16);
        BigInteger gx = new BigInteger("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296", 16);
        BigInteger gy = new BigInteger("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5", 16);
        BigInteger n = new BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551", 16);
        EllipticCurve curve = new EllipticCurve(new ECFieldFp(p), a, b);
        return new ECParameterSpec(curve, new ECPoint(gx, gy), n, 1);
    }
}
