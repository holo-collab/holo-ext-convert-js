package probe.holo.java.util.regex;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.function.Predicate;
import probe.Compat;

/**
 * Stand-in for java.util.regex.Pattern: uses linear-time RE2J when the expression and flags are supported,
 * avoiding stack overflow on long input with alternation like (?:[^'\\]|\\.)*, and falls back to JDK regex
 * for lookarounds, backreferences, or JDK-only flags/regions.
 */
public final class Pattern implements Serializable {
    public static final int UNIX_LINES = 0x01;
    public static final int CASE_INSENSITIVE = 0x02;
    public static final int COMMENTS = 0x04;
    public static final int MULTILINE = 0x08;
    public static final int LITERAL = 0x10;
    public static final int DOTALL = 0x20;
    public static final int UNICODE_CASE = 0x40;
    public static final int CANON_EQ = 0x80;
    public static final int UNICODE_CHARACTER_CLASS = 0x100;

    private static final int RE2_SUPPORTED_FLAGS =
            UNIX_LINES | CASE_INSENSITIVE | MULTILINE | LITERAL | DOTALL | UNICODE_CASE | UNICODE_CHARACTER_CLASS;

    private final String pattern;
    private final int flags;
    final com.google.re2j.Pattern re2;
    private volatile java.util.regex.Pattern jdk;

    private Pattern(String pattern, int flags, com.google.re2j.Pattern re2, java.util.regex.Pattern jdk) {
        this.pattern = pattern;
        this.flags = flags;
        this.re2 = re2;
        this.jdk = jdk;
    }

    public static Pattern compile(String regex) {
        return compile(regex, 0);
    }

    public static Pattern compile(String regex, int flags) {
        if ((flags & ~RE2_SUPPORTED_FLAGS) == 0) {
            try {
                int r2Flags = 0;
                if ((flags & CASE_INSENSITIVE) != 0) r2Flags |= com.google.re2j.Pattern.CASE_INSENSITIVE;
                if ((flags & MULTILINE) != 0) r2Flags |= com.google.re2j.Pattern.MULTILINE;
                if ((flags & DOTALL) != 0) r2Flags |= com.google.re2j.Pattern.DOTALL;
                String expr = (flags & LITERAL) != 0 ? com.google.re2j.Pattern.quote(regex) : regex;
                com.google.re2j.Pattern compiled = com.google.re2j.Pattern.compile(expr, r2Flags);
                return new Pattern(regex, flags, compiled, null);
            } catch (RuntimeException ignored) {
                // RE2J rejects lookarounds, backreferences, \p{Alpha}, possessive quantifiers, etc.: use JDK regex.
            }
        }
        java.util.regex.Pattern j = java.util.regex.Pattern.compile(Compat.regexText(regex), flags);
        return new Pattern(regex, flags, null, j);
    }

    java.util.regex.Pattern jdk() {
        java.util.regex.Pattern j = jdk;
        if (j == null) {
            j = java.util.regex.Pattern.compile(Compat.regexText(pattern), flags);
            jdk = j;
        }
        return j;
    }

    public String pattern() { return pattern; }
    public int flags() { return flags; }
    @Override public String toString() { return pattern; }

    public Matcher matcher(CharSequence input) {
        return new Matcher(this, input);
    }

    public static boolean matches(String regex, CharSequence input) {
        return compile(regex).matcher(input).matches();
    }

    public String[] split(CharSequence input) {
        return split(input, 0);
    }

    public String[] split(CharSequence input, int limit) {
        int index = 0;
        boolean matchLimited = limit > 0;
        ArrayList<String> matchList = new ArrayList<>();
        Matcher m = matcher(input);
        while (m.find()) {
            if (!matchLimited || matchList.size() < limit - 1) {
                if (index == 0 && index == m.start() && m.start() == m.end()) continue;
                matchList.add(input.subSequence(index, m.start()).toString());
                index = m.end();
            } else if (matchList.size() == limit - 1) {
                matchList.add(input.subSequence(index, input.length()).toString());
                index = m.end();
            }
        }
        if (index == 0) return new String[] { input.toString() };
        if (!matchLimited || matchList.size() < limit) {
            matchList.add(input.subSequence(index, input.length()).toString());
        }
        int resultSize = matchList.size();
        if (limit == 0) {
            while (resultSize > 0 && matchList.get(resultSize - 1).isEmpty()) resultSize--;
        }
        return matchList.subList(0, resultSize).toArray(new String[0]);
    }

    public static String quote(String s) {
        return java.util.regex.Pattern.quote(s);
    }

    public Map<String, Integer> namedGroups() {
        return re2 != null ? Collections.unmodifiableMap(re2.namedGroups()) : Collections.emptyMap();
    }

    public Predicate<String> asPredicate() {
        return s -> matcher(s).find();
    }

    public Predicate<String> asMatchPredicate() {
        return s -> matcher(s).matches();
    }
}
