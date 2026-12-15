package org.teavm.classlib.java.net;

/** There is no name lookup inside the module (the app resolves names): lookups fail. */
public class TInetAddress implements java.io.Serializable {
    private final String host;
    private final byte[] addr;

    private TInetAddress(String host, byte[] addr) {
        this.host = host;
        this.addr = addr;
    }

    public static java.net.InetAddress getByName(String host) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException(host + ": name lookup is done by the app");
    }

    public static java.net.InetAddress[] getAllByName(String host) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException(host + ": name lookup is done by the app");
    }

    public static java.net.InetAddress getByAddress(byte[] addr) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException("no addresses in the module");
    }

    public boolean isLoopbackAddress() { return host.equals("localhost") || host.equals("::1") || host.startsWith("127."); }
    public boolean isAnyLocalAddress() { return host.equals("0.0.0.0") || host.equals("::"); }
    public boolean isLinkLocalAddress() { return host.startsWith("169.254.") || host.toLowerCase().startsWith("fe80:"); }
    public boolean isMulticastAddress() { return host.startsWith("224.") || host.startsWith("239.") || host.toLowerCase().startsWith("ff"); }
    public boolean isSiteLocalAddress() { return host.startsWith("10.") || host.startsWith("192.168.") || (host.startsWith("172.") && host.length() > 6 && host.charAt(6) == '.' && host.charAt(4) >= '1' && host.charAt(4) <= '3'); }
    public String getHostName() { return host; }
    public String getHostAddress() { return host; }
    public byte[] getAddress() { return addr.clone(); }
}
