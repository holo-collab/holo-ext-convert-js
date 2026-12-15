package org.teavm.classlib.java.security.spec;

import java.math.BigInteger;

public class TEllipticCurve {
    private final java.security.spec.ECField field;
    private final BigInteger a;
    private final BigInteger b;

    public TEllipticCurve(java.security.spec.ECField field, BigInteger a, BigInteger b) {
        this.field = field;
        this.a = a;
        this.b = b;
    }

    public java.security.spec.ECField getField() { return field; }
    public BigInteger getA() { return a; }
    public BigInteger getB() { return b; }
}
