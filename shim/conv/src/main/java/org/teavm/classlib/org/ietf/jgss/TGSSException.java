package org.teavm.classlib.org.ietf.jgss;

/** Minimal GSSException stand-in. */
public class TGSSException extends Exception {
    public static final int FAILURE = 11;

    private final int major;

    public TGSSException(int majorCode) {
        super("GSS error " + majorCode);
        this.major = majorCode;
    }

    public int getMajor() { return major; }
}
