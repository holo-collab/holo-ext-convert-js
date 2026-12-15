package android.icu.text;

/** Without ICU's data tables: the "NFKC casefold" form is the text in lower case with the common compatibility
 *  forms (full-width letters, ligatures, non-breaking spaces) folded to plain ones. Accents are kept. */
public abstract class Normalizer2 {
    public static Normalizer2 getNFKCCasefoldInstance() {
        return new Normalizer2() {
            @Override public String normalize(CharSequence src) {
                StringBuilder sb = new StringBuilder(src.length());
                for (int i = 0; i < src.length(); ) {
                    int cp = Character.codePointAt(src, i);
                    i += Character.charCount(cp);
                    if (cp >= 0xFF01 && cp <= 0xFF5E) cp = cp - 0xFEE0;       // full-width ASCII
                    else if (cp == 0x3000 || cp == 0x00A0 || cp == 0x2009 || cp == 0x202F) cp = ' ';
                    else if (cp == 0xFB01) { sb.append("fi"); continue; }
                    else if (cp == 0xFB02) { sb.append("fl"); continue; }
                    else if (cp == 0x00DF) { sb.append("ss"); continue; }
                    sb.appendCodePoint(Character.toLowerCase(cp));
                }
                return sb.toString();
            }
        };
    }

    public abstract String normalize(CharSequence src);
}
