package org.teavm.classlib.java.security.spec;

import java.math.BigInteger;

public class TECParameterSpec implements TAlgorithmParameterSpec {
    private final java.security.spec.EllipticCurve curve;
    private final java.security.spec.ECPoint g;
    private final BigInteger n;
    private final int h;

    public TECParameterSpec(
            java.security.spec.EllipticCurve curve,
            java.security.spec.ECPoint g,
            BigInteger n,
            int h) {
        this.curve = curve;
        this.g = g;
        this.n = n;
        this.h = h;
    }

    public java.security.spec.EllipticCurve getCurve() { return curve; }
    public java.security.spec.ECPoint getGenerator() { return g; }
    public BigInteger getOrder() { return n; }
    public int getCofactor() { return h; }
}
