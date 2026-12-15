package org.teavm.classlib.javax.net.ssl;

public interface TX509TrustManager extends javax.net.ssl.TrustManager {
    void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) throws java.security.cert.CertificateException;
    void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) throws java.security.cert.CertificateException;
    java.security.cert.X509Certificate[] getAcceptedIssuers();
}
