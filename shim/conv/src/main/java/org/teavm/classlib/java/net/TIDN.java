package org.teavm.classlib.java.net;

/** Probe addition: ASCII host names pass through; real IDN (punycode) is not implemented. */
public final class TIDN {
    public static final int ALLOW_UNASSIGNED = 1, USE_STD3_ASCII_RULES = 2;
    private TIDN() {}
    public static String toASCII(String s) { return toASCII(s, 0); }
    public static String toASCII(String s, int flags) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 127) throw new IllegalArgumentException("IDN not supported in probe: " + s);
        return s;
    }
    public static String toUnicode(String s) { return s; }
    public static String toUnicode(String s, int flags) { return s; }
}
