package org.teavm.classlib.org.ietf.jgss;

/** Minimal Oid stand-in for SMBJ GSS authentication references. */
public class TOid {
    private final String strOid;

    public TOid(String strOid) throws TGSSException {
        if (strOid == null) throw new TGSSException(TGSSException.FAILURE);
        this.strOid = strOid;
    }

    @Override
    public String toString() { return strOid; }
}
