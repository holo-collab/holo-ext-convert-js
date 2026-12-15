package org.teavm.classlib.java.net;

/** Names only: a module opens no sockets (the app makes the network calls). An extension that carries a small local
 *  web server (NanoHTTPD) to proxy a stream still converts and loads; starting the server fails with a clear text. */
public class TServerSocket implements java.io.Closeable {
    private boolean closed;
    private int port = -1;

    public TServerSocket() throws java.io.IOException {}
    public TServerSocket(int port) throws java.io.IOException { throw new java.io.IOException("a module cannot listen on a port"); }
    public TServerSocket(int port, int backlog) throws java.io.IOException { this(port); }
    public TServerSocket(int port, int backlog, java.net.InetAddress bindAddr) throws java.io.IOException { this(port); }

    public void bind(java.net.SocketAddress endpoint) throws java.io.IOException { throw new java.io.IOException("a module cannot listen on a port"); }
    public void bind(java.net.SocketAddress endpoint, int backlog) throws java.io.IOException { bind(endpoint); }
    public TSocket accept() throws java.io.IOException { throw new java.io.IOException("a module cannot accept connections"); }
    public void setReuseAddress(boolean on) {}
    public boolean getReuseAddress() { return false; }
    public void setSoTimeout(int ms) {}
    public int getLocalPort() { return port; }
    public boolean isClosed() { return closed; }
    public boolean isBound() { return false; }
    @Override public void close() { closed = true; }
}
