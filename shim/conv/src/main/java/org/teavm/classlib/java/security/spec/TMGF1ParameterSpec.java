package org.teavm.classlib.java.security.spec;

public class TMGF1ParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    public static final TMGF1ParameterSpec SHA1 = new TMGF1ParameterSpec("SHA-1");
    public static final TMGF1ParameterSpec SHA224 = new TMGF1ParameterSpec("SHA-224");
    public static final TMGF1ParameterSpec SHA256 = new TMGF1ParameterSpec("SHA-256");
    public static final TMGF1ParameterSpec SHA384 = new TMGF1ParameterSpec("SHA-384");
    public static final TMGF1ParameterSpec SHA512 = new TMGF1ParameterSpec("SHA-512");

    private final String mdName;

    public TMGF1ParameterSpec(String mdName) {
        if (mdName == null) throw new NullPointerException("digest algorithm is null");
        this.mdName = mdName;
    }

    public String getDigestAlgorithm() { return mdName; }
}
