package org.teavm.classlib.org.ietf.jgss;

import org.ietf.jgss.Oid;

/** Minimal GSSName stand-in. */
public interface TGSSName {
    Oid NT_HOSTBASED_SERVICE = (Oid) (Object) createServiceOid();

    private static TOid createServiceOid() {
        try {
            return new TOid("1.2.840.113554.1.2.1.4");
        } catch (TGSSException e) {
            throw new IllegalStateException(e);
        }
    }
}
