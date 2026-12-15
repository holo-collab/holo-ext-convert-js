package android.icu.text;

/** Comparison by code point, with the strength setting deciding whether case (and accents) count: this is not ICU's
 *  language-aware order, only the same API. */
public class Collator implements java.util.Comparator<Object> {
    public static final int PRIMARY = 0, SECONDARY = 1, TERTIARY = 2, QUATERNARY = 3, IDENTICAL = 15;
    public static final int NO_DECOMPOSITION = 16, CANONICAL_DECOMPOSITION = 17;

    int strength = TERTIARY;

    public static Collator getInstance() { return new RuleBasedCollator(); }
    public static Collator getInstance(java.util.Locale locale) { return new RuleBasedCollator(); }

    public void setStrength(int s) { strength = s; }
    public int getStrength() { return strength; }
    public void setDecomposition(int d) {}

    public int compare(String a, String b) {
        if (strength <= SECONDARY) { a = a.toLowerCase(); b = b.toLowerCase(); }
        return a.compareTo(b);
    }

    @Override public int compare(Object a, Object b) { return compare(String.valueOf(a), String.valueOf(b)); }

    public boolean equals(String a, String b) { return compare(a, b) == 0; }
}
