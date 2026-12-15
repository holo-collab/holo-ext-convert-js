package android.icu.text;

import java.text.CharacterIterator;

/** A plain version of ICU's break iterator: words (runs of letters or digits, and single other characters) and
 *  characters (code points). It has no language data, so scripts written without spaces break per character. */
public abstract class BreakIterator {
    public static final int DONE = -1;
    public static final int WORD_NONE = 0;
    public static final int WORD_LETTER = 200;
    public static final int WORD_NUMBER = 100;

    protected String text = "";
    protected int pos = 0;
    protected int status = WORD_NONE;

    public static BreakIterator getWordInstance() { return new Words(); }
    public static BreakIterator getCharacterInstance() { return new Chars(); }

    public void setText(CharacterIterator it) {
        StringBuilder sb = new StringBuilder();
        for (char c = it.first(); c != CharacterIterator.DONE; c = it.next()) sb.append(c);
        setText(sb.toString());
    }

    public void setText(String s) { text = s == null ? "" : s; pos = 0; status = WORD_NONE; }

    public int first() { pos = 0; status = WORD_NONE; return 0; }
    public int current() { return pos; }
    public int getRuleStatus() { return status; }
    public abstract int next();

    private static boolean noSpaces(int c) {
        return c >= 0x3040 && c <= 0x30FF || c >= 0x3400 && c <= 0x9FFF || c >= 0xF900 && c <= 0xFAFF || c >= 0x0E00 && c <= 0x0E7F || c >= 0x20000 && c <= 0x2FFFF;
    }

    private static final class Words extends BreakIterator {
        @Override public int next() {
            if (pos >= text.length()) { status = WORD_NONE; return DONE; }
            int cp = text.codePointAt(pos);
            int start = pos;
            if (Character.isLetter(cp) || Character.isDigit(cp)) {
                boolean digitsOnly = true;
                while (pos < text.length()) {
                    int c = text.codePointAt(pos);
                    if (!(Character.isLetterOrDigit(c) || c == '\'' && pos > start && pos + 1 < text.length() && Character.isLetter(text.codePointAt(pos + 1)))) break;
                    if (!Character.isDigit(c)) digitsOnly = false;
                    pos += Character.charCount(c);
                    // scripts written without spaces: one character at a time
                    if (noSpaces(c)) break;
                }
                status = digitsOnly ? WORD_NUMBER : WORD_LETTER;
            } else {
                pos += Character.charCount(cp);
                status = WORD_NONE;
            }
            return pos;
        }
    }

    private static final class Chars extends BreakIterator {
        @Override public int next() {
            if (pos >= text.length()) return DONE;
            int cp = text.codePointAt(pos);
            pos += Character.charCount(cp);
            // a combining mark stays with the character before it
            while (pos < text.length() && Character.getType(text.codePointAt(pos)) == Character.NON_SPACING_MARK) pos += Character.charCount(text.codePointAt(pos));
            return pos;
        }
    }
}
