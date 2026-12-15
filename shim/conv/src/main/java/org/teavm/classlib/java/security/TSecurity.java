package org.teavm.classlib.java.security;

/** Minimal java.security.Security stand-in. */
public final class TSecurity {
    private TSecurity() {}

    public static String getProperty(String key) { return null; }
}
