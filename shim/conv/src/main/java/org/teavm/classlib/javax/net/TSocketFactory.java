package org.teavm.classlib.javax.net;

import java.io.IOException;
import java.net.Socket;

public abstract class TSocketFactory {
    protected TSocketFactory() {}

    public Socket createSocket(String host, int port) throws IOException {
        throw new IOException("Raw sockets are not available in a module (" + host + ":" + port + ")");
    }
}
