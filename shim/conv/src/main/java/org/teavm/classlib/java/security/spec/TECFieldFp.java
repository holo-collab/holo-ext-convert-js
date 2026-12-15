package org.teavm.classlib.java.security.spec;

import java.math.BigInteger;

public class TECFieldFp implements TECField {
    private final BigInteger p;

    public TECFieldFp(BigInteger p) {
        if (p == null) throw new NullPointerException("p");
        this.p = p;
    }

    public BigInteger getP() { return p; }

    @Override
    public int getFieldSize() { return p.bitLength(); }
}
