package org.teavm.classlib.javax.net.ssl;

public interface THostnameVerifier {
    boolean verify(String hostname, javax.net.ssl.SSLSession session);
}
