package org.teavm.classlib.javax.crypto.spec;

import java.security.spec.AlgorithmParameterSpec;

public class TOAEPParameterSpec implements AlgorithmParameterSpec {
    private final String mdName;
    private final String mgfName;
    private final AlgorithmParameterSpec mgfSpec;
    private final javax.crypto.spec.PSource pSrc;

    public TOAEPParameterSpec(String mdName, String mgfName, AlgorithmParameterSpec mgfSpec, javax.crypto.spec.PSource pSrc) {
        this.mdName = mdName;
        this.mgfName = mgfName;
        this.mgfSpec = mgfSpec;
        this.pSrc = pSrc;
    }

    public String getDigestAlgorithm() { return mdName; }
    public String getMGFAlgorithm() { return mgfName; }
    public AlgorithmParameterSpec getMGFParameters() { return mgfSpec; }
    public javax.crypto.spec.PSource getPSource() { return pSrc; }
}
