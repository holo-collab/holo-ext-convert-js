package org.teavm.classlib.java.security.cert;

/** Only the type: the module never looks at certificates (the app does the TLS). */
public abstract class TCertificate implements java.io.Serializable {
    private final String type;

    protected TCertificate(String type) { this.type = type; }

    public final String getType() { return type; }

    public abstract byte[] getEncoded() throws java.security.cert.CertificateEncodingException;
}
