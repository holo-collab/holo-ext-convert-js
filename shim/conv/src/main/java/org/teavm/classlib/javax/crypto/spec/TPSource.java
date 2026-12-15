package org.teavm.classlib.javax.crypto.spec;

public class TPSource {
    public static final class PSpecified extends TPSource {
        public static final PSpecified DEFAULT = new PSpecified(new byte[0]);
        private final byte[] p;

        public PSpecified(byte[] p) {
            super("PSpecified");
            this.p = p == null ? new byte[0] : p.clone();
        }

        public byte[] getValue() { return p.clone(); }
    }

    private final String pSrcName;

    protected TPSource(String pSrcName) {
        if (pSrcName == null) throw new NullPointerException("pSrcName must be non-null");
        this.pSrcName = pSrcName;
    }

    public String getAlgorithm() { return pSrcName; }
}
