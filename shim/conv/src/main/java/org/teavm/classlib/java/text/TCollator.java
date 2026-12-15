package org.teavm.classlib.java.text;

import java.util.Comparator;
import java.util.Locale;

/** Probe addition: compares by case-insensitive code point order (no locale rules). */
public class TCollator implements Comparator<Object> {
    public static final int PRIMARY = 0, SECONDARY = 1, TERTIARY = 2, IDENTICAL = 3;
    private int strength = TERTIARY;
    public static TCollator getInstance() { return new TCollator(); }
    public static TCollator getInstance(Locale l) { return new TCollator(); }
    public int compare(String a, String b) {
        int c = a.compareToIgnoreCase(b);
        return c != 0 || strength == PRIMARY ? c : a.compareTo(b);
    }
    @Override public int compare(Object a, Object b) { return compare((String) a, (String) b); }
    public boolean equals(String a, String b) { return compare(a, b) == 0; }
    public void setStrength(int s) { strength = s; }
    public int getStrength() { return strength; }
    public void setDecomposition(int d) {}
}
