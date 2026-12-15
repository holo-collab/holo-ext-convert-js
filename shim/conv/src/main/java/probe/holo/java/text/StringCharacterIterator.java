package probe.holo.java.text;

import java.text.CharacterIterator;

/** java.text.StringCharacterIterator, which the module runtime does not carry. */
public class StringCharacterIterator implements CharacterIterator {
    private String text;
    private int begin, end, pos;

    public StringCharacterIterator(String text) { this(text, 0); }
    public StringCharacterIterator(String text, int pos) { this(text, 0, text.length(), pos); }
    public StringCharacterIterator(String text, int begin, int end, int pos) {
        if (text == null) throw new NullPointerException();
        if (begin < 0 || begin > end || end > text.length() || pos < begin || pos > end) throw new IllegalArgumentException("Invalid substring range");
        this.text = text;
        this.begin = begin;
        this.end = end;
        this.pos = pos;
    }

    public void setText(String text) { this.text = text; begin = 0; end = text.length(); pos = 0; }

    @Override public char first() { pos = begin; return current(); }
    @Override public char last() { pos = end > begin ? end - 1 : end; return current(); }
    @Override public char setIndex(int p) {
        if (p < begin || p > end) throw new IllegalArgumentException("Invalid index");
        pos = p;
        return current();
    }
    @Override public char current() { return pos >= begin && pos < end ? text.charAt(pos) : DONE; }
    @Override public char next() {
        if (pos < end - 1) { pos++; return text.charAt(pos); }
        pos = end;
        return DONE;
    }
    @Override public char previous() {
        if (pos > begin) { pos--; return text.charAt(pos); }
        return DONE;
    }
    @Override public int getBeginIndex() { return begin; }
    @Override public int getEndIndex() { return end; }
    @Override public int getIndex() { return pos; }
    @Override public Object clone() { return new StringCharacterIterator(text, begin, end, pos); }
}
