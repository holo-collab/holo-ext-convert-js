package org.teavm.classlib.javax.net.ssl;

/**
 * SSLContext for a module that does no TLS itself: the app's own network layer does it, with its own certificate
 * checks. getInstance, init and getSocketFactory work, but what an extension puts in (trust managers, key managers,
 * a random source) is not used. An extension that asked to trust every certificate therefore still gets
 * normal certificate checking.
 */
public class TSSLContext {
    private final String protocol;

    private TSSLContext(String protocol) { this.protocol = protocol; }

    public static TSSLContext getInstance(String protocol) throws java.security.NoSuchAlgorithmException {
        if (protocol == null) throw new java.security.NoSuchAlgorithmException("null protocol");
        return new TSSLContext(protocol);
    }

    public static TSSLContext getDefault() throws java.security.NoSuchAlgorithmException { return new TSSLContext("Default"); }

    public final String getProtocol() { return protocol; }

    public final void init(javax.net.ssl.KeyManager[] km, javax.net.ssl.TrustManager[] tm, probe.holo.java.security.SecureRandom random) {}

    public final javax.net.ssl.SSLSocketFactory getSocketFactory() { return (javax.net.ssl.SSLSocketFactory) (Object) new Factory(); }

    private static final class Factory extends TSSLSocketFactory {
    }
}
