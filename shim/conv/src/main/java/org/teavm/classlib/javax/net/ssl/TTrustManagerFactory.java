package org.teavm.classlib.javax.net.ssl;

import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.X509Certificate;
import javax.net.ssl.TrustManager;

/** Minimal TrustManagerFactory stand-in: the host performs TLS verification. */
public class TTrustManagerFactory {
    private final String algorithm;

    private TTrustManagerFactory(String algorithm) {
        this.algorithm = algorithm;
    }

    public static final String getDefaultAlgorithm() { return "X509"; }

    public static TTrustManagerFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (algorithm == null) throw new NoSuchAlgorithmException("null algorithm");
        return new TTrustManagerFactory(algorithm);
    }

    public final String getAlgorithm() { return algorithm; }
    public final void init(KeyStore ks) throws KeyStoreException {}

    public final TrustManager[] getTrustManagers() {
        return new TrustManager[] { new StubTrustManager() };
    }

    private static final class StubTrustManager implements TX509TrustManager {
        @Override public void checkClientTrusted(X509Certificate[] chain, String authType) {}
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType) {}
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }
}
