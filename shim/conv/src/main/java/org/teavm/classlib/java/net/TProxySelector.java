package org.teavm.classlib.java.net;

public abstract class TProxySelector {
    public static TProxySelector getDefault() { return null; }
    public abstract java.util.List<java.net.Proxy> select(java.net.URI uri);
    public abstract void connectFailed(java.net.URI uri, java.net.SocketAddress sa, java.io.IOException ioe);
}
