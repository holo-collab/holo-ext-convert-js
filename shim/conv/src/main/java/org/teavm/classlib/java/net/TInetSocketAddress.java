package org.teavm.classlib.java.net;

public class TInetSocketAddress extends java.net.SocketAddress {
    private final String host;
    private final int port;

    public TInetSocketAddress(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public TInetSocketAddress(int port) { this("0.0.0.0", port); }

    public static TInetSocketAddress createUnresolved(String host, int port) { return new TInetSocketAddress(host, port); }

    public final int getPort() { return port; }
    public final String getHostName() { return host; }
    public final String getHostString() { return host; }
    @Override public String toString() { return host + ":" + port; }
}
