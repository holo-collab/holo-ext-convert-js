package probe.holo.javax.lang.model;

/** The two questions about names that script engines ask: is this a Java keyword, is this a Java name. */
public enum SourceVersion {
    RELEASE_0, RELEASE_1, RELEASE_2, RELEASE_3, RELEASE_4, RELEASE_5, RELEASE_6, RELEASE_7, RELEASE_8, RELEASE_9, RELEASE_10, RELEASE_11,
    RELEASE_12, RELEASE_13, RELEASE_14, RELEASE_15, RELEASE_16, RELEASE_17, RELEASE_18, RELEASE_19, RELEASE_20, RELEASE_21;

    public static SourceVersion latestSupported() { return RELEASE_21; }
    public static SourceVersion latest() { return RELEASE_21; }

    private static final java.util.Set<String> KEYWORDS = new java.util.HashSet<>(java.util.Arrays.asList(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue", "default", "do",
        "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof",
        "int", "interface", "long", "native", "new", "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void", "volatile", "while",
        "true", "false", "null", "_"));


    public static boolean isKeyword(CharSequence s) { return KEYWORDS.contains(s.toString()); }

    public static boolean isIdentifier(CharSequence s) {
        if (s.length() == 0 || !Character.isJavaIdentifierStart(s.charAt(0))) return false;
        for (int i = 1; i < s.length(); i++) if (!Character.isJavaIdentifierPart(s.charAt(i))) return false;
        return true;
    }

    public static boolean isName(CharSequence s) {
        for (String part : s.toString().split("\\.", -1)) if (!isIdentifier(part) || isKeyword(part)) return false;
        return true;
    }
}
