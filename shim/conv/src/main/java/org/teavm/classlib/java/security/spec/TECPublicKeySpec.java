package org.teavm.classlib.java.security.spec;

public class TECPublicKeySpec implements TKeySpec {
    private final java.security.spec.ECPoint w;
    private final java.security.spec.ECParameterSpec params;

    public TECPublicKeySpec(java.security.spec.ECPoint w, java.security.spec.ECParameterSpec params) {
        this.w = w;
        this.params = params;
    }

    public java.security.spec.ECPoint getW() { return w; }
    public java.security.spec.ECParameterSpec getParams() { return params; }
}
