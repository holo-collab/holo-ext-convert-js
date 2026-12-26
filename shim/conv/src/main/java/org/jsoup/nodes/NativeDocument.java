package org.jsoup.nodes;

import java.util.List;
import org.jsoup.select.Elements;
import org.jsoup.select.Evaluator;
import org.jsoup.select.NodeFilter;
import org.jsoup.select.NodeVisitor;
import probe.HostNative;

/**
 * Lightweight Document backed by a parsed HTML5 arena in the host's native Rust `HtmlStore`.
 */
public final class NativeDocument extends Document {
    public final int docId;
    private final String loc;

    NativeDocument(int docId, String location) {
        super(location == null ? "" : location);
        this.docId = docId;
        this.loc = location == null ? "" : location;
    }

    @Override public String location() {
        return loc;
    }

    @Override public String baseUri() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_BASE_URI, "", "");
    }

    @Override protected void doSetBaseUri(String baseUri) {
        HostNative.htmlStr(docId, 0, NativeJsoup.STR_SET_BASE_URI, baseUri == null ? "" : baseUri, "");
    }

    @Override public Element head() {
        int id = HostNative.htmlInt(docId, 0, NativeJsoup.INT_HEAD, "");
        return id >= 0 ? NativeJsoup.wrapElement(this, id) : super.head();
    }

    @Override public Element body() {
        int id = HostNative.htmlInt(docId, 0, NativeJsoup.INT_BODY, "");
        return id >= 0 ? NativeJsoup.wrapElement(this, id) : super.body();
    }

    @Override public String title() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_TITLE, "", "");
    }

    @Override public void title(String title) {
        Element t = selectFirst("title");
        if (t != null) {
            t.text(title);
        } else {
            Element h = head();
            if (h != null) h.appendElement("title").text(title);
        }
    }

    @Override public String nodeName() { return "#document"; }
    @Override public String tagName() { return "#root"; }
    @Override public String normalName() { return "#root"; }
    @Override public Document ownerDocument() { return this; }
    @Override public Element root() { return this; }
    @Override public boolean hasParent() { return false; }

    @Override public String text() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_TEXT, "", "");
    }

    @Override public String wholeText() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_WHOLE_TEXT, "", "");
    }

    @Override public String ownText() { return ""; }
    @Override public boolean hasText() { return HostNative.htmlInt(docId, 0, NativeJsoup.INT_HAS_TEXT, "") == 1; }

    @Override public Element text(String text) {
        Element b = body();
        if (b != null) b.text(text);
        return this;
    }

    @Override public String data() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_DATA, "", "");
    }

    @Override public String html() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_INNER_HTML, "", "");
    }

    @Override public String outerHtml() {
        return NativeJsoup.strOp(docId, 0, NativeJsoup.STR_OUTER_HTML, "", "");
    }

    @Override public String toString() {
        return outerHtml();
    }

    @Override public Elements select(String cssQuery) {
        return NativeJsoup.select(this, docId, 0, cssQuery, this);
    }

    @Override public Element selectFirst(String cssQuery) {
        return NativeJsoup.selectFirst(this, docId, 0, cssQuery);
    }

    @Override public Element expectFirst(String cssQuery) {
        Element el = selectFirst(cssQuery);
        if (el == null) throw new IllegalArgumentException("No elements matched the query '" + cssQuery + "'");
        return el;
    }

    @Override public Element getElementById(String id) {
        if (id == null) return null;
        int found = HostNative.htmlInt(docId, 0, NativeJsoup.INT_GET_BY_ID, id);
        return found >= 0 ? NativeJsoup.wrapElement(this, found) : null;
    }

    @Override public Elements getElementsByTag(String tagName) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_BY_TAG, tagName == null ? "" : tagName);
    }

    @Override public Elements getElementsByClass(String className) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_BY_CLASS, className == null ? "" : className);
    }

    @Override public Elements getElementsByAttribute(String key) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_BY_ATTR, key == null ? "" : key);
    }

    @Override public Elements getElementsByAttributeValue(String key, String value) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_BY_ATTR_VAL,
                (key == null ? "" : key) + "\u001f" + (value == null ? "" : value));
    }

    @Override public Elements getElementsContainingText(String searchText) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_CONTAINING_TEXT, searchText == null ? "" : searchText);
    }

    @Override public Elements getElementsContainingOwnText(String searchText) {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_CONTAINING_OWN_TEXT, searchText == null ? "" : searchText);
    }

    @Override public Elements getAllElements() {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_ALL_ELEMENTS, "");
    }

    @Override public Elements children() {
        return NativeJsoup.idsOp(this, docId, 0, NativeJsoup.IDS_CHILDREN, "");
    }

    @Override public Element child(int index) {
        int id = HostNative.htmlInt(docId, 0, NativeJsoup.INT_CHILD_AT, Integer.toString(index));
        if (id < 0) throw new IndexOutOfBoundsException("Index: " + index);
        return NativeJsoup.wrapElement(this, id);
    }

    @Override public int childrenSize() {
        int n = HostNative.htmlInt(docId, 0, NativeJsoup.INT_CHILDREN_SIZE, "");
        return n < 0 ? 0 : n;
    }

    @Override public int childNodeSize() {
        int n = HostNative.htmlInt(docId, 0, NativeJsoup.INT_CHILD_NODE_SIZE, "");
        return n < 0 ? 0 : n;
    }

    @Override public List<Node> childNodes() {
        return NativeJsoup.childNodes(this, docId, 0);
    }

    @Override public List<Node> childNodesCopy() {
        return NativeJsoup.childNodes(this, docId, 0);
    }

    // ---- Fallback Materialization for exotic Document ops

    @Override public Elements select(Evaluator evaluator) {
        return NativeJsoup.materialize(this, docId, 0).select(evaluator);
    }

    @Override public Element selectFirst(Evaluator evaluator) {
        return NativeJsoup.materialize(this, docId, 0).selectFirst(evaluator);
    }

    @Override public Elements selectXpath(String xpath) {
        return NativeJsoup.materialize(this, docId, 0).selectXpath(xpath);
    }

    @Override public Element traverse(NodeVisitor nodeVisitor) {
        return NativeJsoup.materialize(this, docId, 0).traverse(nodeVisitor);
    }

    @Override public Element filter(NodeFilter nodeFilter) {
        return NativeJsoup.materialize(this, docId, 0).filter(nodeFilter);
    }

    @Override public List<FormElement> forms() {
        return ((Document) NativeJsoup.materialize(this, docId, 0)).forms();
    }

    @Override public Document clone() {
        return (Document) NativeJsoup.materialize(this, docId, 0);
    }
}
