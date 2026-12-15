package probe.holo.java.util.regex;

import java.util.Collections;
import java.util.Map;

/** Stand-in for java.util.regex.Matcher paired with probe.holo.java.util.regex.Pattern. */
public final class Matcher implements MatchResult {
    private Pattern parent;
    private CharSequence text;
    private int from;
    private int to;
    private boolean transparentBounds;
    private boolean anchoringBounds = true;
    private com.google.re2j.Matcher r2;
    private java.util.regex.Matcher jm;

    Matcher(Pattern parent, CharSequence text) {
        this.parent = parent;
        this.text = text;
        this.from = 0;
        this.to = text.length();
        initBackend();
    }

    private void initBackend() {
        if (parent.re2 != null && from == 0 && to == text.length() && !transparentBounds && anchoringBounds) {
            r2 = parent.re2.matcher(text);
            jm = null;
        } else {
            r2 = null;
            jm = parent.jdk().matcher(text);
            if (from != 0 || to != text.length()) jm.region(from, to);
            jm.useTransparentBounds(transparentBounds);
            jm.useAnchoringBounds(anchoringBounds);
        }
    }

    private java.util.regex.Matcher ensureJdk() {
        if (jm == null) {
            jm = parent.jdk().matcher(text);
            if (from != 0 || to != text.length()) jm.region(from, to);
            jm.useTransparentBounds(transparentBounds);
            jm.useAnchoringBounds(anchoringBounds);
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

    @Override public int start() { return r2 != null ? r2.start() : jm.start(); }
    @Override public int start(int group) { return r2 != null ? r2.start(group) : jm.start(group); }
    @Override public int start(String name) { return r2 != null ? r2.start(name) : ensureJdk().start(name); }
    @Override public int end() { return r2 != null ? r2.end() : jm.end(); }
    @Override public int end(int group) { return r2 != null ? r2.end(group) : jm.end(group); }
    @Override public int end(String name) { return r2 != null ? r2.end(name) : ensureJdk().end(name); }
    @Override public String group() { return r2 != null ? r2.group() : jm.group(); }
    @Override public String group(int group) { return r2 != null ? r2.group(group) : jm.group(group); }
    @Override public String group(String name) { return r2 != null ? r2.group(name) : ensureJdk().group(name); }
    @Override public int groupCount() { return r2 != null ? r2.groupCount() : jm.groupCount(); }

    public boolean matches() { return r2 != null ? r2.matches() : jm.matches(); }
    public boolean find() { return r2 != null ? r2.find() : jm.find(); }
    public boolean find(int start) { return r2 != null ? r2.find(start) : jm.find(start); }
    public boolean lookingAt() { return r2 != null ? r2.lookingAt() : jm.lookingAt(); }

    public static String quoteReplacement(String s) {
        return java.util.regex.Matcher.quoteReplacement(s);
    }

    public Matcher appendReplacement(StringBuffer sb, String replacement) {
        if (r2 != null) r2.appendReplacement(sb, replacement); else jm.appendReplacement(sb, replacement);
        return this;
    }

    public Matcher appendReplacement(StringBuilder sb, String replacement) {
        if (r2 != null) r2.appendReplacement(sb, replacement);
        else {
            StringBuffer buf = new StringBuffer();
            jm.appendReplacement(buf, replacement);
            sb.append(buf);
        }
        return this;
    }

    public StringBuffer appendTail(StringBuffer sb) {
        return r2 != null ? r2.appendTail(sb) : jm.appendTail(sb);
    }

    public StringBuilder appendTail(StringBuilder sb) {
        if (r2 != null) return r2.appendTail(sb);
        StringBuffer buf = new StringBuffer();
        jm.appendTail(buf);
        sb.append(buf);
        return sb;
    }

    public String replaceAll(String replacement) {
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
