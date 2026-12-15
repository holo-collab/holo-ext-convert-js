package android.icu.text;

import java.text.CharacterIterator;

/** Finds a pattern in a text under a collator's strength (case-insensitive unless the strength tells case counts). */
public class StringSearch {
    public static final int DONE = -1;
    private String pattern, target = "";
    private final RuleBasedCollator collator;
    private boolean overlapping;
    private int from = 0, matchStart = DONE;

    public StringSearch(String pattern, CharacterIterator target, RuleBasedCollator collator) {
        this.pattern = pattern;
        this.collator = collator;
        setTarget(target);
    }

    public void setPattern(String p) { pattern = p; from = 0; matchStart = DONE; }
    public void setTarget(CharacterIterator it) {
        StringBuilder sb = new StringBuilder();
        for (char c = it.first(); c != CharacterIterator.DONE; c = it.next()) sb.append(c);
        target = sb.toString();
        from = 0;
        matchStart = DONE;
    }
    public void setOverlapping(boolean on) { overlapping = on; }

    private int find(int start) {
        boolean fold = collator == null || collator.getStrength() <= Collator.SECONDARY;
        String t = fold ? target.toLowerCase() : target, p = fold ? pattern.toLowerCase() : pattern;
        return p.isEmpty() ? DONE : t.indexOf(p, start);
    }

    public int first() { from = 0; return next(); }

    public int next() {
        matchStart = find(from);
        if (matchStart != DONE) from = overlapping ? matchStart + 1 : matchStart + pattern.length();
        return matchStart;
    }

    public String getMatchedText() { return matchStart == DONE ? null : target.substring(matchStart, Math.min(target.length(), matchStart + pattern.length())); }
}
