package org.teavm.classlib.java.security.spec;

public class TX509EncodedKeySpec implements TKeySpec {
    private final byte[] encodedKey;

    public TX509EncodedKeySpec(byte[] encodedKey) {
        this.encodedKey = encodedKey == null ? new byte[0] : encodedKey.clone();
    }

    public byte[] getEncoded() { return encodedKey.clone(); }
    public final String getFormat() { return "X.509"; }
}
