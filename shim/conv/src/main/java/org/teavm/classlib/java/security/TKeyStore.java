package org.teavm.classlib.java.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;

/** Minimal KeyStore stand-in: the host handles TLS trust and certificates. */
public class TKeyStore {
    public interface LoadStoreParameter {}

    private final String type;

    protected TKeyStore(String type) { this.type = type; }

    public static final String getDefaultType() { return "JKS"; }

    public static TKeyStore getInstance(String type) throws KeyStoreException {
        if (type == null) throw new KeyStoreException("null type");
        return new TKeyStore(type);
    }

    public final String getType() { return type; }
    public final void load(LoadStoreParameter param) throws IOException, NoSuchAlgorithmException, CertificateException {}
    public final void load(InputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {}
    public final void setCertificateEntry(String alias, Certificate cert) throws KeyStoreException {}
}
