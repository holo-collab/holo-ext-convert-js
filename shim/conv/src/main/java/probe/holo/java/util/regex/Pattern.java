package probe.holo.java.util.regex;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import probe.Compat;

/**
 * Stand-in for java.util.regex.Pattern:
 * 1. Uses native JS `RegExp` (QuickJS C `libregexp` / Apple JSC YARR) for standard Java regexes.
 * 2. Falls back to linear-time RE2J for Java-only constructs (`\p{...}`, named groups) and long
 *    inputs with alternation-in-quantifier backtracking risk.
 * 3. Falls back to JDK regex for lookarounds/backreferences/regions unsupported by RE2J.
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

    private static final int CACHE_MAX = 128;
    private static final Map<String, Pattern> CACHE = new LinkedHashMap<String, Pattern>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Pattern> eldest) {
            return size() > CACHE_MAX;
        }
    };

    private final String pattern;
    private final int flags;
    final JsRegex.Compiled js;
    private volatile com.google.re2j.Pattern re2;
    private volatile boolean re2Tried;
    private volatile java.util.regex.Pattern jdk;

    private Pattern(String pattern, int flags, JsRegex.Compiled js, com.google.re2j.Pattern re2, java.util.regex.Pattern jdk) {
        this.pattern = pattern;
        this.flags = flags;
        this.js = js;
        this.re2 = re2;
        this.re2Tried = re2 != null;
        this.jdk = jdk;
    }

    public static Pattern compile(String regex) {
        return compile(regex, 0);
    }

    public static Pattern compile(String regex, int flags) {
        String key = flags == 0 ? regex : (flags + "\u0000" + regex);
        Pattern cached = CACHE.get(key);
        if (cached != null) return cached;

        JsRegex.Compiled js = JsRegex.tryCompile(regex, flags);
        if (js != null) {
            Pattern p = new Pattern(regex, flags, js, null, null);
            CACHE.put(key, p);
            return p;
        }
        com.google.re2j.Pattern r2 = tryCompileRe2(regex, flags);
        Pattern p;
        if (r2 != null) {
            p = new Pattern(regex, flags, null, r2, null);
        } else {
            java.util.regex.Pattern j = java.util.regex.Pattern.compile(Compat.regexText(regex), flags);
            p = new Pattern(regex, flags, null, null, j);
        }
        CACHE.put(key, p);
        return p;
    }

    private static com.google.re2j.Pattern tryCompileRe2(String regex, int flags) {
        if ((flags & ~RE2_SUPPORTED_FLAGS) != 0) return null;
        try {
            int r2Flags = 0;
            if ((flags & CASE_INSENSITIVE) != 0) r2Flags |= com.google.re2j.Pattern.CASE_INSENSITIVE;
            if ((flags & MULTILINE) != 0) r2Flags |= com.google.re2j.Pattern.MULTILINE;
            if ((flags & DOTALL) != 0) r2Flags |= com.google.re2j.Pattern.DOTALL;
            String expr = (flags & LITERAL) != 0 ? com.google.re2j.Pattern.quote(regex) : regex;
            return com.google.re2j.Pattern.compile(expr, r2Flags);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    com.google.re2j.Pattern re2() {
        if (!re2Tried) {
            re2 = tryCompileRe2(pattern, flags);
            re2Tried = true;
        }
        return re2;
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
        com.google.re2j.Pattern r = re2();
        return r != null ? Collections.unmodifiableMap(r.namedGroups()) : Collections.emptyMap();
    }

    public Predicate<String> asPredicate() {
        return s -> matcher(s).find();
    }

    public Predicate<String> asMatchPredicate() {
        return s -> matcher(s).matches();
    }
}
