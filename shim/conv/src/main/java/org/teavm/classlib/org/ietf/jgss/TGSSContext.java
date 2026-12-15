package org.teavm.classlib.org.ietf.jgss;

/** Minimal GSSContext stand-in. */
public interface TGSSContext {
    void requestMutualAuth(boolean state) throws TGSSException;
    void requestCredDeleg(boolean state) throws TGSSException;
    boolean isEstablished();
    byte[] initSecContext(byte[] inputBuf, int offset, int len) throws TGSSException;
}
