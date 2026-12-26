package org.jsoup.nodes;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.parser.HtmlTreeBuilder;
import org.jsoup.parser.Parser;
import org.jsoup.parser.Tag;
import org.jsoup.select.Elements;
import org.jsoup.select.NativeElements;
import probe.FastByteInputStream;
import probe.HostNative;

/**
 * Bridge between `org.jsoup.*` API calls and the host's native Rust HTML5/CSS engine (`holoHost.html*`).
 * Automatically falls back to pure-Java Jsoup on JVM runs, older hosts without `holoHost.htmlParse`,
 * XML parsers, or unsupported exotic selectors.
 */
public final class NativeJsoup {
    public static final boolean AVAILABLE = HostNative.hasHtml();
    static final Tag DUMMY_TAG = Tag.valueOf("div");

    // Must match `crates/ext-js/src/html.rs::int_op`.
    public static final int INT_SELECT_FIRST = 0;
    public static final int INT_PARENT = 1;
    public static final int INT_NEXT_ELEM_SIB = 2;
    public static final int INT_PREV_ELEM_SIB = 3;
    public static final int INT_BODY = 4;
    public static final int INT_HEAD = 5;
    public static final int INT_CHILD_AT = 6;
    public static final int INT_CHILDREN_SIZE = 7;
    public static final int INT_CHILD_NODE_SIZE = 8;
    public static final int INT_CLOSEST = 9;
    public static final int INT_GET_BY_ID = 10;
    public static final int INT_HAS_ATTR = 11;
    public static final int INT_HAS_CLASS = 12;
    public static final int INT_IS_BLOCK = 13;
    public static final int INT_IS_SELECTOR = 14;
    public static final int INT_HAS_TEXT = 15;
    public static final int INT_ELEM_SIB_INDEX = 16;
    public static final int INT_REMOVE = 17;
    public static final int INT_EMPTY = 18;
    public static final int INT_REMOVE_ATTR = 19;
    public static final int INT_ADD_CLASS = 20;
    public static final int INT_REMOVE_CLASS = 21;
    public static final int INT_TOGGLE_CLASS = 22;
    public static final int INT_UNWRAP = 23;
    public static final int INT_APPEND_ELEMENT = 24;
    public static final int INT_PREPEND_ELEMENT = 25;

    // Must match `crates/ext-js/src/html.rs::ids_op`.
    public static final int IDS_SELECT = 0;
    public static final int IDS_CHILDREN = 1;
    public static final int IDS_PARENTS = 2;
    public static final int IDS_PREV_ELEM_SIBS = 3;
    public static final int IDS_NEXT_ELEM_SIBS = 4;
    public static final int IDS_SIBLING_ELEMS = 5;
    public static final int IDS_BY_TAG = 6;
    public static final int IDS_BY_CLASS = 7;
    public static final int IDS_BY_ATTR = 8;
    public static final int IDS_BY_ATTR_VAL = 9;
    public static final int IDS_CONTAINING_TEXT = 10;
    public static final int IDS_CONTAINING_OWN_TEXT = 11;
    public static final int IDS_NOT_SELECTOR = 12;
    public static final int IDS_NEXT_MATCHING = 13;
    public static final int IDS_PREV_MATCHING = 14;
    public static final int IDS_ALL_ELEMENTS = 15;

    // Must match `crates/ext-js/src/html.rs::str_op`.
    public static final int STR_ATTR = 0;
    public static final int STR_ABS_URL = 1;
    public static final int STR_TEXT = 2;
    public static final int STR_OWN_TEXT = 3;
    public static final int STR_WHOLE_TEXT = 4;
    public static final int STR_WHOLE_OWN_TEXT = 5;
    public static final int STR_DATA = 6;
    public static final int STR_INNER_HTML = 7;
    public static final int STR_OUTER_HTML = 8;
    public static final int STR_TAG_NAME = 9;
    public static final int STR_NORMAL_NAME = 10;
    public static final int STR_ID = 11;
    public static final int STR_CLASS_NAME = 12;
    public static final int STR_VAL = 13;
    public static final int STR_TITLE = 14;
    public static final int STR_LOCATION = 15;
    public static final int STR_BASE_URI = 16;
    public static final int STR_SET_ATTR = 17;
    public static final int STR_SET_TEXT = 18;
    public static final int STR_SET_HTML = 19;
    public static final int STR_APPEND_HTML = 20;
    public static final int STR_PREPEND_HTML = 21;
    public static final int STR_BEFORE_HTML = 22;
    public static final int STR_AFTER_HTML = 23;
    public static final int STR_ATTRS_SERIALIZED = 24;
    public static final int STR_CHILD_NODES_SERIALIZED = 25;
    public static final int STR_NEXT_SIBLING_SERIALIZED = 26;
    public static final int STR_PREV_SIBLING_SERIALIZED = 27;
    public static final int STR_UNESCAPE_ENTITIES = 28;
    public static final int STR_SET_BASE_URI = 29;
    public static final int STR_SET_TAG_NAME = 30;
    public static final int STR_SET_VAL = 31;

    private NativeJsoup() {}

    // ---- Entry points redirected from `org.jsoup.Jsoup` / `org.jsoup.parser.Parser`

    public static Document parse(String html) {
        return parse(html, "");
    }

    public static Document parse(String html, String baseUri) {
        if (!AVAILABLE || html == null) {
            return Jsoup.parse(html == null ? "" : html, baseUri == null ? "" : baseUri);
        }
        String bu = baseUri == null ? "" : baseUri;
        int docId = HostNative.htmlParseStr(html, bu, 0);
        return docId >= 0 ? new NativeDocument(docId, bu) : Jsoup.parse(html, bu);
    }

    public static Document parse(String html, Parser parser) {
        return parse(html, "", parser);
    }

    public static Document parse(String html, String baseUri, Parser parser) {
        if (!AVAILABLE || (parser != null && !(parser.getTreeBuilder() instanceof HtmlTreeBuilder))) {
            return Jsoup.parse(html, baseUri == null ? "" : baseUri, parser);
        }
        return parse(html, baseUri);
    }

    public static Document parseBodyFragment(String bodyHtml) {
        return parseBodyFragment(bodyHtml, "");
    }

    public static Document parseBodyFragment(String bodyHtml, String baseUri) {
        if (!AVAILABLE || bodyHtml == null) {
            return Jsoup.parseBodyFragment(bodyHtml == null ? "" : bodyHtml, baseUri == null ? "" : baseUri);
        }
        String bu = baseUri == null ? "" : baseUri;
        int docId = HostNative.htmlParseStr(bodyHtml, bu, 1);
        return docId >= 0 ? new NativeDocument(docId, bu) : Jsoup.parseBodyFragment(bodyHtml, bu);
    }

    public static Document parseBytes(byte[] bytes, int off, int len, String baseUri) {
        String bu = baseUri == null ? "" : baseUri;
        if (!AVAILABLE) {
            return Jsoup.parse(new String(bytes, off, len, java.nio.charset.StandardCharsets.UTF_8), bu);
        }
        int docId = HostNative.htmlParseBytes(bytes, off, len, bu, 0);
        if (docId >= 0) {
            return new NativeDocument(docId, bu);
        }
        return Jsoup.parse(new String(bytes, off, len, java.nio.charset.StandardCharsets.UTF_8), bu);
    }

    public static Document parse(InputStream in, String charsetName, String baseUri) throws IOException {
        if (!AVAILABLE || in == null) {
            return Jsoup.parse(in, charsetName, baseUri == null ? "" : baseUri);
        }
        String bu = baseUri == null ? "" : baseUri;
        boolean utf8 = charsetName == null || charsetName.isEmpty()
                || charsetName.equalsIgnoreCase("UTF-8") || charsetName.equalsIgnoreCase("UTF8");
        if (in instanceof FastByteInputStream) {
            FastByteInputStream fb = (FastByteInputStream) in;
            int off = fb.currentPos();
            int len = fb.remainingLen();
            try {
                if (utf8) {
                    return parseBytes(fb.rawBuf, off, len, bu);
                }
                Charset cs = probe.Compat.charsetForName(charsetName);
                return parse(new String(fb.rawBuf, off, len, cs), bu);
            } finally {
                fb.close();
            }
        }
        byte[] all = readAllBytes(in);
        if (utf8) {
            return parseBytes(all, 0, all.length, bu);
        }
        Charset cs = probe.Compat.charsetForName(charsetName);
        return parse(new String(all, cs), bu);
    }

    public static Document parse(InputStream in, String charsetName, String baseUri, Parser parser) throws IOException {
        if (!AVAILABLE || (parser != null && !(parser.getTreeBuilder() instanceof HtmlTreeBuilder))) {
            return Jsoup.parse(in, charsetName, baseUri == null ? "" : baseUri, parser);
        }
        return parse(in, charsetName, baseUri);
    }

    public static String unescapeEntities(String str, boolean inAttribute) {
        if (str == null || str.indexOf('&') < 0) return str;
        if (AVAILABLE) {
            String res = HostNative.htmlStr(-1, -1, STR_UNESCAPE_ENTITIES, str, inAttribute ? "1" : "0");
            if (res != null) return res;
        }
        return Parser.unescapeEntities(str, inAttribute);
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (n > 0) baos.write(buf, 0, n);
            }
            return baos.toByteArray();
        } finally {
            try { in.close(); } catch (IOException ignored) {}
        }
    }

    // ---- Shared wrapping & decoding helpers

    public static Element wrapElement(NativeDocument doc, int nodeId) {
        if (nodeId < 0) return null;
        if (nodeId == 0) return doc;
        return new NativeElement(doc, doc.docId, nodeId);
    }

    public static Elements wrapIds(NativeDocument doc, HostNative.JsIntArray arr) {
        int n = arr.getLength();
        int[] ids = new int[n];
        NativeElements out = new NativeElements(doc, doc.docId, ids, n);
        for (int i = 0; i < n; i++) {
            int id = arr.get(i);
            ids[i] = id;
            out.addInternal(id == 0 ? doc : new NativeElement(doc, doc.docId, id));
        }
        return out;
    }

    public static Elements select(NativeDocument doc, int docId, int nodeId, String cssQuery, Element self) {
        HostNative.JsIntArray ids = HostNative.htmlIds(docId, nodeId, IDS_SELECT, cssQuery);
        if (ids != null) return wrapIds(doc, ids);
        return materialize(doc, docId, nodeId).select(cssQuery);
    }

    public static Element selectFirst(NativeDocument doc, int docId, int nodeId, String cssQuery) {
        int id = HostNative.htmlInt(docId, nodeId, INT_SELECT_FIRST, cssQuery);
        if (id >= 0) return wrapElement(doc, id);
        if (id == -1) return null;
        return materialize(doc, docId, nodeId).selectFirst(cssQuery);
    }

    public static boolean is(NativeDocument doc, int docId, int nodeId, String cssQuery) {
        int r = HostNative.htmlInt(docId, nodeId, INT_IS_SELECTOR, cssQuery);
        if (r == 0 || r == 1) return r == 1;
        return materialize(doc, docId, nodeId).is(cssQuery);
    }

    public static Element closest(NativeDocument doc, int docId, int nodeId, String cssQuery) {
        int id = HostNative.htmlInt(docId, nodeId, INT_CLOSEST, cssQuery);
        if (id >= 0) return wrapElement(doc, id);
        if (id == -1) return null;
        return materialize(doc, docId, nodeId).closest(cssQuery);
    }

    public static Elements idsOp(NativeDocument doc, int docId, int nodeId, int op, String arg) {
        HostNative.JsIntArray ids = HostNative.htmlIds(docId, nodeId, op, arg);
        if (ids != null) return wrapIds(doc, ids);
        return new Elements();
    }

    public static String strOp(int docId, int nodeId, int op, String a1, String a2) {
        String s = HostNative.htmlStr(docId, nodeId, op, a1, a2);
        return s == null ? "" : s;
    }

    public static Set<String> classNames(int docId, int nodeId) {
        String cn = strOp(docId, nodeId, STR_CLASS_NAME, "", "");
        Set<String> set = new LinkedHashSet<>();
        if (!cn.isEmpty()) {
            int i = 0;
            int n = cn.length();
            while (i < n) {
                while (i < n && cn.charAt(i) <= ' ') i++;
                int start = i;
                while (i < n && cn.charAt(i) > ' ') i++;
                if (i > start) set.add(cn.substring(start, i));
            }
        }
        return set;
    }

    public static Attributes attributes(int docId, int nodeId) {
        Attributes out = new Attributes();
        String raw = HostNative.htmlStr(docId, nodeId, STR_ATTRS_SERIALIZED, "", "");
        if (raw == null || raw.isEmpty()) return out;
        int pos = 0;
        int n = raw.length();
        while (pos < n) {
            int colon1 = raw.indexOf(':', pos);
            if (colon1 < 0) break;
            int klen = Integer.parseInt(raw.substring(pos, colon1));
            int kstart = colon1 + 1;
            String k = raw.substring(kstart, kstart + klen);
            pos = kstart + klen;
            int colon2 = raw.indexOf(':', pos);
            if (colon2 < 0) break;
            int vlen = Integer.parseInt(raw.substring(pos, colon2));
            int vstart = colon2 + 1;
            String v = raw.substring(vstart, vstart + vlen);
            pos = vstart + vlen;
            out.put(k, v);
        }
        return out;
    }

    public static Node decodeSerializedNode(NativeDocument doc, String item) {
        if (item == null || item.isEmpty()) return null;
        char kind = item.charAt(0);
        String payload = item.substring(1);
        switch (kind) {
            case 'E':
                return wrapElement(doc, Integer.parseInt(payload));
            case 'T':
                return new TextNode(payload);
            case 'D':
                return new DataNode(payload);
            case 'C':
                return new Comment(payload);
            case 'X':
                return new DocumentType(payload, "", "");
            default:
                return null;
        }
    }

    public static List<Node> childNodes(NativeDocument doc, int docId, int nodeId) {
        List<Node> out = new ArrayList<>();
        String raw = HostNative.htmlStr(docId, nodeId, STR_CHILD_NODES_SERIALIZED, "", "");
        if (raw == null || raw.isEmpty()) return out;
        int pos = 0;
        int n = raw.length();
        while (pos < n) {
            int colon = raw.indexOf(':', pos);
            if (colon < 0) break;
            int len = Integer.parseInt(raw.substring(pos, colon));
            int start = colon + 1;
            Node node = decodeSerializedNode(doc, raw.substring(start, start + len));
            if (node != null) out.add(node);
            pos = start + len;
        }
        return out;
    }

    public static List<TextNode> textNodes(NativeDocument doc, int docId, int nodeId) {
        List<TextNode> out = new ArrayList<>();
        for (Node n : childNodes(doc, docId, nodeId)) {
            if (n instanceof TextNode) out.add((TextNode) n);
        }
        return out;
    }

    public static List<DataNode> dataNodes(NativeDocument doc, int docId, int nodeId) {
        List<DataNode> out = new ArrayList<>();
        for (Node n : childNodes(doc, docId, nodeId)) {
            if (n instanceof DataNode) out.add((DataNode) n);
        }
        return out;
    }

    public static Node siblingNode(NativeDocument doc, int docId, int nodeId, boolean next) {
        String raw = HostNative.htmlStr(docId, nodeId, next ? STR_NEXT_SIBLING_SERIALIZED : STR_PREV_SIBLING_SERIALIZED, "", "");
        return decodeSerializedNode(doc, raw);
    }

    /** Fallback materialization: parses just this element (or full document when nodeId==0) in pure-Java Jsoup. */
    public static Element materialize(NativeDocument doc, int docId, int nodeId) {
        String baseUri = strOp(docId, nodeId, STR_BASE_URI, "", "");
        String html = strOp(docId, nodeId, STR_OUTER_HTML, "", "");
        if (nodeId == 0) {
            return Parser.htmlParser().parseInput(html, baseUri);
        }
        Document frag = Parser.parseBodyFragment(html, baseUri);
        Element first = frag.body().firstElementChild();
        return first != null ? first : frag.body();
    }
}
