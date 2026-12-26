package probe.holo.java.util.regex;

import java.util.Collections;
import java.util.Map;
import org.teavm.jso.JSObject;

/** Stand-in for java.util.regex.Matcher backed by native JS RegExp with RE2J and JDK fallback. */
public final class Matcher implements MatchResult {
    private Pattern parent;
    private CharSequence text;
    private String textStr;
    private int from;
    private int to;
    private boolean transparentBounds;
    private boolean anchoringBounds = true;

    // Native JS RegExp state
    private JsRegex.Compiled js;
    private JSObject jsMatch;
    private int jsSearchPos;
    private int jsAppendPos;
    private int jsStart;
    private int jsEnd;

    // Fallback backends
    private com.google.re2j.Matcher r2;
    private java.util.regex.Matcher jm;

    Matcher(Pattern parent, CharSequence text) {
        this.parent = parent;
        this.text = text;
        this.textStr = null;
        this.from = 0;
        this.to = text.length();
        initBackend();
    }

    private String str() {
        if (textStr == null) textStr = text.toString();
        return textStr;
    }

    private void initBackend() {
        js = null;
        jsMatch = null;
        jsSearchPos = 0;
        jsAppendPos = 0;
        jsStart = -1;
        jsEnd = -1;
        r2 = null;
        jm = null;

        boolean fullRegion = from == 0 && to == text.length() && !transparentBounds && anchoringBounds;
        if (fullRegion && parent.js != null && !(parent.js.backtrackRisk && text.length() > 4096)) {
            js = parent.js;
            return;
        }
        if (fullRegion) {
            com.google.re2j.Pattern rp = parent.re2();
            if (rp != null) {
                r2 = rp.matcher(text);
                return;
            }
        }
        jm = parent.jdk().matcher(text);
        if (from != 0 || to != text.length()) jm.region(from, to);
        jm.useTransparentBounds(transparentBounds);
        jm.useAnchoringBounds(anchoringBounds);
    }

    private java.util.regex.Matcher ensureJdk() {
        if (jm == null) {
            jm = parent.jdk().matcher(text);
            if (from != 0 || to != text.length()) jm.region(from, to);
            jm.useTransparentBounds(transparentBounds);
            jm.useAnchoringBounds(anchoringBounds);
            js = null;
            jsMatch = null;
            r2 = null;
        }
        return jm;
    }

    public Pattern pattern() { return parent; }

    public Matcher usePattern(Pattern newPattern) {
        if (newPattern == null) throw new IllegalArgumentException("Pattern cannot be null");
        parent = newPattern;
        initBackend();
        return this;
    }

    public Matcher reset() {
        from = 0;
        to = text.length();
        initBackend();
        return this;
    }

    public Matcher reset(CharSequence input) {
        text = input;
        textStr = null;
        return reset();
    }

    public MatchResult toMatchResult() {
        final int gc = groupCount();
        final int[] starts = new int[gc + 1];
        final int[] ends = new int[gc + 1];
        final String[] groups = new String[gc + 1];
        for (int i = 0; i <= gc; i++) {
            starts[i] = start(i);
            ends[i] = end(i);
            groups[i] = group(i);
        }
        final Pattern p = parent;
        return new MatchResult() {
            @Override public int start() { return starts[0]; }
            @Override public int start(int g) { return starts[g]; }
            @Override public int start(String name) { return p.namedGroups().containsKey(name) ? starts[p.namedGroups().get(name)] : Matcher.this.start(name); }
            @Override public int end() { return ends[0]; }
            @Override public int end(int g) { return ends[g]; }
            @Override public int end(String name) { return p.namedGroups().containsKey(name) ? ends[p.namedGroups().get(name)] : Matcher.this.end(name); }
            @Override public String group() { return groups[0]; }
            @Override public String group(int g) { return groups[g]; }
            @Override public String group(String name) { return p.namedGroups().containsKey(name) ? groups[p.namedGroups().get(name)] : Matcher.this.group(name); }
            @Override public int groupCount() { return gc; }
        };
    }

    private void checkJsMatch() {
        if (jsMatch == null) throw new IllegalStateException("No match found");
    }

    @Override public int start() {
        if (js != null) { checkJsMatch(); return jsStart; }
        return r2 != null ? r2.start() : jm.start();
    }

    @Override public int start(int group) {
        if (js != null) {
            checkJsMatch();
            if (group == 0) return jsStart;
            if (group < 0 || group > js.groupCount) throw new IndexOutOfBoundsException("No group " + group);
            if (JsRegex.HAS_INDICES) return JsRegex.matchGroupStart(jsMatch, group);
            // Fallback for engines without RegExp 'd' flag: find exact group offset via RE2J/JDK on matched slice
            String g = JsRegex.matchGroup(jsMatch, group);
            if (g == null) return -1;
            int idx = str().indexOf(g, jsStart);
            return (idx >= 0 && idx + g.length() <= jsEnd) ? idx : -1;
        }
        return r2 != null ? r2.start(group) : jm.start(group);
    }

    @Override public int start(String name) {
        return r2 != null ? r2.start(name) : ensureJdk().start(name);
    }

    @Override public int end() {
        if (js != null) { checkJsMatch(); return jsEnd; }
        return r2 != null ? r2.end() : jm.end();
    }

    @Override public int end(int group) {
        if (js != null) {
            checkJsMatch();
            if (group == 0) return jsEnd;
            if (group < 0 || group > js.groupCount) throw new IndexOutOfBoundsException("No group " + group);
            if (JsRegex.HAS_INDICES) return JsRegex.matchGroupEnd(jsMatch, group);
            String g = JsRegex.matchGroup(jsMatch, group);
            if (g == null) return -1;
            int s = start(group);
            return s < 0 ? -1 : s + g.length();
        }
        return r2 != null ? r2.end(group) : jm.end(group);
    }

    @Override public int end(String name) {
        return r2 != null ? r2.end(name) : ensureJdk().end(name);
    }

    @Override public String group() {
        if (js != null) { checkJsMatch(); return JsRegex.matchGroup(jsMatch, 0); }
        return r2 != null ? r2.group() : jm.group();
    }

    @Override public String group(int group) {
        if (js != null) {
            checkJsMatch();
            if (group < 0 || group > js.groupCount) throw new IndexOutOfBoundsException("No group " + group);
            return JsRegex.matchGroup(jsMatch, group);
        }
        return r2 != null ? r2.group(group) : jm.group(group);
    }

    @Override public String group(String name) {
        return r2 != null ? r2.group(name) : ensureJdk().group(name);
    }

    @Override public int groupCount() {
        if (js != null) return js.groupCount;
        return r2 != null ? r2.groupCount() : jm.groupCount();
    }

    public boolean matches() {
        if (js != null) {
            String s = str();
            JSObject m = JsRegex.execAt(js.reY, s, 0);
            if (m != null) {
                String g0 = JsRegex.matchGroup(m, 0);
                if (g0 != null && g0.length() == s.length()) {
                    jsMatch = m;
                    jsStart = 0;
                    jsEnd = s.length();
                    jsSearchPos = s.length();
                    return true;
                }
            }
            jsMatch = null;
            jsStart = -1;
            jsEnd = -1;
            return false;
        }
        return r2 != null ? r2.matches() : jm.matches();
    }

    public boolean lookingAt() {
        if (js != null) {
            String s = str();
            JSObject m = JsRegex.execAt(js.reY, s, 0);
            if (m != null) {
                String g0 = JsRegex.matchGroup(m, 0);
                jsMatch = m;
                jsStart = 0;
                jsEnd = g0 == null ? 0 : g0.length();
                jsSearchPos = jsEnd;
                return true;
            }
            jsMatch = null;
            jsStart = -1;
            jsEnd = -1;
            return false;
        }
        return r2 != null ? r2.lookingAt() : jm.lookingAt();
    }

    public boolean find() {
        if (js != null) {
            String s = str();
            if (jsSearchPos > s.length()) {
                jsMatch = null;
                return false;
            }
            JSObject m = JsRegex.execAt(js.reG, s, jsSearchPos);
            if (m != null) {
                jsMatch = m;
                jsStart = JsRegex.matchIndex(m);
                String g0 = JsRegex.matchGroup(m, 0);
                jsEnd = jsStart + (g0 == null ? 0 : g0.length());
                jsSearchPos = (jsEnd == jsStart) ? jsEnd + 1 : jsEnd;
                return true;
            }
            jsMatch = null;
            jsSearchPos = s.length() + 1;
            return false;
        }
        return r2 != null ? r2.find() : jm.find();
    }

    public boolean find(int start) {
        if (js != null) {
            String s = str();
            if (start < 0 || start > s.length()) throw new IndexOutOfBoundsException("Illegal start index");
            jsSearchPos = start;
            jsMatch = null;
            return find();
        }
        return r2 != null ? r2.find(start) : jm.find(start);
    }

    public static String quoteReplacement(String s) {
        return java.util.regex.Matcher.quoteReplacement(s);
    }

    private void appendJsReplacement(StringBuilder out, String replacement) {
        checkJsMatch();
        String s = str();
        out.append(s, jsAppendPos, jsStart);
        int i = 0;
        int n = replacement.length();
        while (i < n) {
            char c = replacement.charAt(i);
            if (c == '\\') {
                i++;
                if (i < n) out.append(replacement.charAt(i++));
            } else if (c == '$') {
                i++;
                if (i >= n) throw new IllegalArgumentException("Illegal group reference: group index is missing");
                char d = replacement.charAt(i);
                if (d < '0' || d > '9') throw new IllegalArgumentException("Illegal group reference");
                int refNum = d - '0';
                i++;
                while (i < n) {
                    char next = replacement.charAt(i);
                    if (next < '0' || next > '9') break;
                    int nextNum = refNum * 10 + (next - '0');
                    if (nextNum > js.groupCount) break;
                    refNum = nextNum;
                    i++;
                }
                String g = group(refNum);
                if (g != null) out.append(g);
            } else {
                out.append(c);
                i++;
            }
        }
        jsAppendPos = jsEnd;
    }

    public Matcher appendReplacement(StringBuffer sb, String replacement) {
        if (js != null) {
            StringBuilder tmp = new StringBuilder();
            appendJsReplacement(tmp, replacement);
            sb.append(tmp);
            return this;
        }
        if (r2 != null) r2.appendReplacement(sb, replacement); else jm.appendReplacement(sb, replacement);
        return this;
    }

    public Matcher appendReplacement(StringBuilder sb, String replacement) {
        if (js != null) {
            appendJsReplacement(sb, replacement);
            return this;
        }
        if (r2 != null) r2.appendReplacement(sb, replacement);
        else {
            StringBuffer buf = new StringBuffer();
            jm.appendReplacement(buf, replacement);
            sb.append(buf);
        }
        return this;
    }

    public StringBuffer appendTail(StringBuffer sb) {
        if (js != null) {
            String s = str();
            sb.append(s, jsAppendPos, s.length());
            jsAppendPos = s.length();
            return sb;
        }
        return r2 != null ? r2.appendTail(sb) : jm.appendTail(sb);
    }

    public StringBuilder appendTail(StringBuilder sb) {
        if (js != null) {
            String s = str();
            sb.append(s, jsAppendPos, s.length());
            jsAppendPos = s.length();
            return sb;
        }
        if (r2 != null) return r2.appendTail(sb);
        StringBuffer buf = new StringBuffer();
        jm.appendTail(buf);
        sb.append(buf);
        return sb;
    }

    public String replaceAll(String replacement) {
        if (js != null) {
            reset();
            if (replacement.indexOf('$') < 0 && replacement.indexOf('\\') < 0) {
                String res = JsRegex.replaceLiteral(js.reG, str(), replacement);
                if (res != null) return res;
            }
            if (!find()) return str();
            StringBuilder sb = new StringBuilder(str().length());
            do {
                appendJsReplacement(sb, replacement);
            } while (find());
            appendTail(sb);
            return sb.toString();
        }
        return r2 != null ? r2.replaceAll(replacement) : jm.replaceAll(replacement);
    }

    public String replaceAll(java.util.function.Function<MatchResult, String> replacer) {
        reset();
        StringBuffer sb = new StringBuffer();
        while (find()) appendReplacement(sb, replacer.apply(toMatchResult()));
        appendTail(sb);
        return sb.toString();
    }

    public String replaceFirst(String replacement) {
        if (js != null) {
            reset();
            if (replacement.indexOf('$') < 0 && replacement.indexOf('\\') < 0) {
                String res = JsRegex.replaceLiteral(js.reFirst, str(), replacement);
                if (res != null) return res;
            }
            if (!find()) return str();
            StringBuilder sb = new StringBuilder(str().length());
            appendJsReplacement(sb, replacement);
            appendTail(sb);
            return sb.toString();
        }
        return r2 != null ? r2.replaceFirst(replacement) : jm.replaceFirst(replacement);
    }

    public String replaceFirst(java.util.function.Function<MatchResult, String> replacer) {
        reset();
        StringBuffer sb = new StringBuffer();
        if (find()) appendReplacement(sb, replacer.apply(toMatchResult()));
        appendTail(sb);
        return sb.toString();
    }

    public Matcher region(int start, int end) {
        if (start < 0 || start > text.length() || end < 0 || end > text.length() || start > end) {
            throw new IndexOutOfBoundsException("start=" + start + ", end=" + end);
        }
        from = start;
        to = end;
        initBackend();
        return this;
    }

    public int regionStart() { return from; }
    public int regionEnd() { return to; }
    public boolean hasTransparentBounds() { return transparentBounds; }

    public Matcher useTransparentBounds(boolean b) {
        transparentBounds = b;
        initBackend();
        return this;
    }

    public boolean hasAnchoringBounds() { return anchoringBounds; }

    public Matcher useAnchoringBounds(boolean b) {
        anchoringBounds = b;
        initBackend();
        return this;
    }

    public boolean hitEnd() { return ensureJdk().hitEnd(); }
    public boolean requireEnd() { return ensureJdk().requireEnd(); }
    public Map<String, Integer> namedGroups() { return parent != null ? parent.namedGroups() : Collections.emptyMap(); }
    @Override public String toString() { return jm != null ? jm.toString() : "Matcher[" + parent + "]"; }
}
