package probe.holo.java.util.regex;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import probe.HostNative;

/**
 * Native JS RegExp backend (QuickJS C `libregexp` / Apple JSC YARR) for `probe.holo.java.util.regex`.
 * Only accepts Java regexes whose semantics match JS RegExp identically, and guards against
 * backtracking blowups on long inputs by falling back to linear-time RE2J.
 */
final class JsRegex {
    static final boolean HAS_INDICES = !HostNative.IS_JVM && probeHasIndices();

    private JsRegex() {}

    @JSBody(script = "try { return new RegExp('a', 'd').hasIndices === true; } catch (e) { return false; }")
    private static native boolean probeHasIndices();

    @JSBody(params = {"src", "flags"}, script = "try { return new RegExp(src, flags); } catch (e) { return null; }")
    static native JSObject compile(String src, String flags);

    @JSBody(params = {"re", "str", "pos"}, script = "try { re.lastIndex = pos; return re.exec(str); } catch (e) { return null; }")
    static native JSObject execAt(JSObject re, String str, int pos);

    @JSBody(params = {"m"}, script = "return m.index | 0;")
    static native int matchIndex(JSObject m);

    @JSBody(params = {"m"}, script = "return m.length | 0;")
    static native int matchLength(JSObject m);

    @JSBody(params = {"m", "g"}, script = "var v = m[g]; return v === undefined ? null : v;")
    static native String matchGroup(JSObject m, int g);

    @JSBody(params = {"m", "g"}, script = "var ind = m.indices; if (!ind || !ind[g]) return -1; return ind[g][0] | 0;")
    static native int matchGroupStart(JSObject m, int g);

    @JSBody(params = {"m", "g"}, script = "var ind = m.indices; if (!ind || !ind[g]) return -1; return ind[g][1] | 0;")
    static native int matchGroupEnd(JSObject m, int g);

    @JSBody(params = {"re", "str", "repl"}, script = "try { re.lastIndex = 0; return str.replace(re, function() { return repl; }); } catch (e) { return null; }")
    static native String replaceLiteral(JSObject re, String str, String repl);

    static final class Compiled {
        final JSObject reG;       // global ('g' + flags [+ 'd'])
        final JSObject reY;       // sticky ('y' + flags [+ 'd'])
        final JSObject reFirst;   // non-global (flags [+ 'd']) for fast replaceFirst
        final int groupCount;
        final boolean backtrackRisk;

        Compiled(JSObject reG, JSObject reY, JSObject reFirst, int groupCount, boolean backtrackRisk) {
            this.reG = reG;
            this.reY = reY;
            this.reFirst = reFirst;
            this.groupCount = groupCount;
            this.backtrackRisk = backtrackRisk;
        }
    }

    private static final int SUPPORTED_FLAGS =
            Pattern.UNIX_LINES | Pattern.CASE_INSENSITIVE | Pattern.MULTILINE
            | Pattern.LITERAL | Pattern.DOTALL | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

    static Compiled tryCompile(String rawRegex, int flags) {
        if (HostNative.IS_JVM || rawRegex == null) return null;
        if ((flags & ~SUPPORTED_FLAGS) != 0) return null;

        int effFlags = flags;
        String expr = rawRegex;
        if ((effFlags & Pattern.LITERAL) != 0) {
            expr = escapeJsLiteral(expr);
        } else {
            // Peel off leading inline flag groups like (?i), (?s), (?m), (?is), (?im), (?ims).
            while (expr.startsWith("(?")) {
                int close = expr.indexOf(')');
                if (close < 3) break;
                int add = 0;
                boolean ok = true;
                for (int i = 2; i < close; i++) {
                    char c = expr.charAt(i);
                    if (c == 'i') add |= Pattern.CASE_INSENSITIVE;
                    else if (c == 'm') add |= Pattern.MULTILINE;
                    else if (c == 's') add |= Pattern.DOTALL;
                    else if (c == 'u') add |= Pattern.UNICODE_CASE;
                    else { ok = false; break; }
                }
                if (!ok) break;
                effFlags |= add;
                expr = expr.substring(close + 1);
            }
            String translated = translateJavaToJs(expr, effFlags);
            if (translated == null) return null;
            expr = translated;
        }

        StringBuilder fb = new StringBuilder(6);
        if ((effFlags & Pattern.CASE_INSENSITIVE) != 0) fb.append('i');
        if ((effFlags & Pattern.MULTILINE) != 0) fb.append('m');
        if ((effFlags & Pattern.DOTALL) != 0) fb.append('s');
        String baseFlags = fb.toString();
        String dFlag = HAS_INDICES ? "d" : "";

        JSObject reG = compile(expr, "g" + baseFlags + dFlag);
        if (reG == null) return null;
        JSObject reY = compile(expr, "y" + baseFlags + dFlag);
        JSObject reFirst = compile(expr, baseFlags + dFlag);
        if (reY == null || reFirst == null) return null;

        int gc = countCapturingGroups(expr);
        boolean risk = hasBacktrackRisk(expr);
        return new Compiled(reG, reY, reFirst, gc, risk);
    }

    private static String escapeJsLiteral(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ("\\^$.*+?()[]{}|/".indexOf(c) >= 0) sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * Validates that a Java regex has identical semantics in JS RegExp (without 'u' flag),
     * translating `\A`/`\z` when safe, and rejecting Java-only constructs (possessive quantifiers,
     * `\p{...}`, `\G`, `\Z`, `\Q`, nested char classes, scoped flags, named groups, etc.).
     */
    private static String translateJavaToJs(String expr, int flags) {
        int n = expr.length();
        boolean multiline = (flags & Pattern.MULTILINE) != 0;
        StringBuilder out = null;
        boolean inClass = false;
        for (int i = 0; i < n; i++) {
            char c = expr.charAt(i);
            if (c == '\\') {
                if (i + 1 >= n) return null;
                char d = expr.charAt(i + 1);
                if (d == 'p' || d == 'P' || d == 'G' || d == 'Z' || d == 'Q' || d == 'E'
                        || d == 'X' || d == 'h' || d == 'H' || d == 'v' || d == 'V' || d == 'R'
                        || d == 'k' || d == 'c') {
                    return null;
                }
                if (d == 'A' || d == 'z') {
                    if (inClass || multiline) return null;
                    if (out == null) {
                        out = new StringBuilder(n);
                        out.append(expr, 0, i);
                    }
                    out.append(d == 'A' ? '^' : '$');
                    i++;
                    continue;
                }
                // Backreferences \1..\9 inside lookarounds or with >9 groups: reject if >= 10 or let JS handle \1..\9
                if (out != null) out.append(c).append(d);
                i++;
                continue;
            }
            if (inClass) {
                if (c == ']') {
                    inClass = false;
                } else if (c == '[') {
                    // Java nested character class `[a-z[0-9]]` or intersection `[a-z&&[^bc]]`
                    return null;
                } else if (c == '&' && i + 1 < n && expr.charAt(i + 1) == '&') {
                    return null;
                }
                if (out != null) out.append(c);
                continue;
            }
            if (c == '[') {
                inClass = true;
                if (out != null) out.append(c);
                continue;
            }
            // Possessive quantifiers: *+, ++, ?+, }+
            if ((c == '*' || c == '+' || c == '?' || c == '}') && i + 1 < n && expr.charAt(i + 1) == '+') {
                return null;
            }
            if (c == '(' && i + 1 < n && expr.charAt(i + 1) == '?') {
                if (i + 2 >= n) return null;
                char d = expr.charAt(i + 2);
                // Allow standard non-capturing (?:), lookahead (?=), (?!), lookbehind (?<=), (?<!)
                // Reject inline/scoped flags (?i...), atomic (?>...), named groups (?<name>...)
                if (d == ':' || d == '=' || d == '!') {
                    // OK
                } else if (d == '<' && i + 3 < n && (expr.charAt(i + 3) == '=' || expr.charAt(i + 3) == '!')) {
                    // Lookbehind OK
                } else {
                    return null;
                }
            }
            if (out != null) out.append(c);
        }
        return out == null ? expr : out.toString();
    }

    private static int countCapturingGroups(String expr) {
        int count = 0;
        boolean inClass = false;
        int n = expr.length();
        for (int i = 0; i < n; i++) {
            char c = expr.charAt(i);
            if (c == '\\') { i++; continue; }
            if (inClass) { if (c == ']') inClass = false; continue; }
            if (c == '[') { inClass = true; continue; }
            if (c == '(') {
                if (i + 1 < n && expr.charAt(i + 1) == '?') continue;
                count++;
            }
        }
        return count;
    }

    /** Conservative check for patterns like `(?:[^'\\]|\\.)*` that can recurse deeply in backtracking engines. */
    private static boolean hasBacktrackRisk(String expr) {
        int n = expr.length();
        boolean inClass = false;
        int depth = 0;
        boolean[] hasAltOrQuant = new boolean[32];
        for (int i = 0; i < n; i++) {
            char c = expr.charAt(i);
            if (c == '\\') { i++; continue; }
            if (inClass) { if (c == ']') inClass = false; continue; }
            if (c == '[') { inClass = true; continue; }
            if (c == '(') {
                if (depth < 31) {
                    depth++;
                    hasAltOrQuant[depth] = false;
                }
            } else if (c == ')') {
                boolean riskyGroup = depth > 0 && depth < 32 && hasAltOrQuant[depth];
                if (depth > 0) depth--;
                if (riskyGroup && i + 1 < n) {
                    char next = expr.charAt(i + 1);
                    if (next == '*' || next == '+' || next == '{') return true;
                }
                if (riskyGroup && depth > 0 && depth < 32) hasAltOrQuant[depth] = true;
            } else if ((c == '|' || c == '*' || c == '+' || c == '{') && depth > 0 && depth < 32) {
                hasAltOrQuant[depth] = true;
            }
        }
        return false;
    }
}
