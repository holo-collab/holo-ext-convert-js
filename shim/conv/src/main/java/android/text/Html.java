package android.text;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * Html.fromHtml for the module: the result is the plain text of the markup (tags removed, entities decoded,
 * line breaks for br and block elements). Styles, links and images are dropped.
 */
public final class Html {
    public static final int FROM_HTML_MODE_LEGACY = 0, FROM_HTML_MODE_COMPACT = 63, FROM_HTML_MODE_NORMAL = 1, FROM_HTML_SEPARATOR_LINE_BREAK_PARAGRAPH = 1;
    public static final int TO_HTML_PARAGRAPH_LINES_CONSECUTIVE = 0, TO_HTML_PARAGRAPH_LINES_INDIVIDUAL = 1;

    private Html() {}

    public static Spanned fromHtml(String source) { return fromHtml(source, FROM_HTML_MODE_LEGACY); }

    public static Spanned fromHtml(String source, int flags) {
        if (source == null) return new SpannedString("");
        Document doc = Jsoup.parseBodyFragment(source);
        doc.outputSettings().prettyPrint(false);
        StringBuilder sb = new StringBuilder();
        walk(doc.body(), sb);
        return new SpannedString(sb.toString().replace(' ', ' ').replaceAll("\\s+$", ""));
    }

    public static Spanned fromHtml(String source, int flags, Object imageGetter, Object tagHandler) { return fromHtml(source, flags); }

    public static Spanned fromHtml(String source, Object imageGetter, Object tagHandler) { return fromHtml(source, FROM_HTML_MODE_LEGACY); }

    public static String escapeHtml(CharSequence text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else if (c == '&') sb.append("&amp;");
            else if (c == '"') sb.append("&quot;");
            else if (c == '\'') sb.append("&#39;");
            else sb.append(c);
        }
        return sb.toString();
    }

    private static void walk(Node n, StringBuilder sb) {
        if (n instanceof TextNode) {
            sb.append(((TextNode) n).getWholeText());
            return;
        }
        String tag = n instanceof Element ? ((Element) n).normalName() : "";
        if (tag.equals("br")) {
            sb.append('\n');
            return;
        }
        boolean block = tag.equals("p") || tag.equals("div") || tag.equals("li") || tag.equals("h1") || tag.equals("h2") || tag.equals("h3")
                || tag.equals("h4") || tag.equals("h5") || tag.equals("h6") || tag.equals("blockquote") || tag.equals("ul") || tag.equals("ol");
        if (block && sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
        for (Node c : n.childNodes()) walk(c, sb);
        if (block && (sb.length() == 0 || sb.charAt(sb.length() - 1) != '\n')) sb.append('\n');
    }
}
