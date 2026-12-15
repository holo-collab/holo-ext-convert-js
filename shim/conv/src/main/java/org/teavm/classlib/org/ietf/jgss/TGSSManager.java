package org.teavm.classlib.org.ietf.jgss;

import org.ietf.jgss.GSSContext;
import org.ietf.jgss.GSSCredential;
import org.ietf.jgss.GSSName;
import org.ietf.jgss.Oid;

/** Minimal GSSManager stand-in: fails with a clear GSSException if context creation/init is invoked at runtime. */
public abstract class TGSSManager {
    public static TGSSManager getInstance() { return new StubManager(); }

    public abstract GSSName createName(String nameStr, Oid nameType) throws TGSSException;
    public abstract GSSContext createContext(GSSName peer, Oid mech, GSSCredential myCred, int lifetime) throws TGSSException;

    private static final class StubManager extends TGSSManager {
        @Override
        public GSSName createName(String nameStr, Oid nameType) {
            return (GSSName) (Object) new TGSSName() {};
        }

        @Override
        public GSSContext createContext(GSSName peer, Oid mech, GSSCredential myCred, int lifetime) throws TGSSException {
            throw new TGSSException(TGSSException.FAILURE);
        }
    }
}
