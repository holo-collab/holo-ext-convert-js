package org.teavm.classlib.java.security.spec;

import java.math.BigInteger;

public class TECPoint {
    public static final TECPoint POINT_INFINITY = new TECPoint();

    private final BigInteger x;
    private final BigInteger y;

    private TECPoint() {
        this.x = null;
        this.y = null;
    }

    public TECPoint(BigInteger x, BigInteger y) {
        if (x == null || y == null) throw new NullPointerException("ECPoint coordinates must not be null");
        this.x = x;
        this.y = y;
    }

    public BigInteger getAffineX() { return x; }
    public BigInteger getAffineY() { return y; }
}
