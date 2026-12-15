package android.text;

/** The plain text of some markup; toString() gives it back. */
public class SpannedString implements Spanned {
    private final String text;

    public SpannedString(CharSequence text) { this.text = text.toString(); }

    @Override public int length() { return text.length(); }
    @Override public char charAt(int i) { return text.charAt(i); }
    @Override public CharSequence subSequence(int s, int e) { return new SpannedString(text.substring(s, e)); }
    @Override public String toString() { return text; }
}
