package org.teavm.classlib.java.security.cert;

import java.io.InputStream;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;

/** Minimal CertificateFactory stand-in returning a stub X509Certificate. */
public class TCertificateFactory {
    private final String type;

    protected TCertificateFactory(String type) { this.type = type; }

    public static TCertificateFactory getInstance(String type) throws CertificateException {
        if (type == null) throw new CertificateException("null type");
        return new TCertificateFactory(type);
    }

    public final String getType() { return type; }

    public final Certificate generateCertificate(InputStream inStream) throws CertificateException {
        return new TX509Certificate() {
            @Override public byte[] getEncoded() { return new byte[0]; }
            @Override public void verify(PublicKey key) {}
            @Override public void verify(PublicKey key, String sigProvider) {}
            @Override public PublicKey getPublicKey() { return null; }
            @Override public String toString() { return "X.509 stub certificate"; }
        };
    }
}
