package org.teavm.classlib.java.text;

/** Probe addition: identity normalisation (fine for already-composed text; a known gap otherwise). */
public final class TNormalizer {
    public enum Form { NFD, NFC, NFKD, NFKC }
    private TNormalizer() {}
    public static String normalize(CharSequence src, Form form) { return src.toString(); }
    public static boolean isNormalized(CharSequence src, Form form) { return true; }
}
