package org.teavm.classlib.java.net;

/** Names only: the module never opens a connection itself, the app does (and decides about proxies). */
public class TProxy {
    public enum Type { DIRECT, HTTP, SOCKS }

    public static final TProxy NO_PROXY = new TProxy();
    private final Type type;
    private final java.net.SocketAddress address;

    private TProxy() {
        this.type = Type.DIRECT;
        this.address = null;
    }

    public TProxy(Type type, java.net.SocketAddress address) {
        this.type = type;
        this.address = address;
    }

    public Type type() { return type; }
    public java.net.SocketAddress address() { return address; }
}
