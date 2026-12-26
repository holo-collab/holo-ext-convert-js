package org.jsoup.nodes;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jsoup.parser.Tag;
import org.jsoup.select.Elements;
import org.jsoup.select.Evaluator;
import org.jsoup.select.NodeFilter;
import org.jsoup.select.NodeVisitor;
import probe.HostNative;

/**
 * Lightweight Element backed by a node inside the host's native Rust HTML5 arena.
 * Avoids JS DOM tree allocation while preserving full `org.jsoup.nodes.Element` compatibility.
 */
public final class NativeElement extends Element {
    public final NativeDocument doc;
    public final int docId;
    public final int nodeId;

    NativeElement(NativeDocument doc, int docId, int nodeId) {
        super(NativeJsoup.DUMMY_TAG, null);
        this.doc = doc;
        this.docId = docId;
        this.nodeId = nodeId;
    }

    public Element nativeParent() {
        int pid = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_PARENT, "");
        return pid >= 0 ? NativeJsoup.wrapElement(doc, pid) : null;
    }

    @Override public boolean hasParent() {
        return HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_PARENT, "") >= 0;
    }

    @Override public Element parentElement() {
        return nativeParent();
    }

    @Override public Document ownerDocument() {
        return doc;
    }

    @Override public Element root() {
        return doc;
    }

    @Override public String baseUri() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_BASE_URI, "", "");
    }

    @Override protected void doSetBaseUri(String baseUri) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_BASE_URI, baseUri == null ? "" : baseUri, "");
    }

    // ---- Tag / Identity / Classes

    @Override public String nodeName() { return tagName(); }

    @Override public String tagName() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_TAG_NAME, "", "");
    }

    @Override public String normalName() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_NORMAL_NAME, "", "");
    }

    @Override public Tag tag() {
        return Tag.valueOf(tagName());
    }

    @Override public Element tagName(String tagName) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_TAG_NAME, tagName == null ? "" : tagName, "");
        return this;
    }

    @Override public boolean isBlock() {
        return HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_IS_BLOCK, "") == 1;
    }

    @Override public String id() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_ID, "", "");
    }

    @Override public Element id(String id) {
        return attr("id", id);
    }

    @Override public String className() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_CLASS_NAME, "", "");
    }

    @Override public Set<String> classNames() {
        return NativeJsoup.classNames(docId, nodeId);
    }

    @Override public Element classNames(Set<String> classNames) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String c : classNames) {
            if (!first) sb.append(' ');
            first = false;
            sb.append(c);
        }
        return attr("class", sb.toString());
    }

    @Override public boolean hasClass(String className) {
        return className != null && HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_HAS_CLASS, className) == 1;
    }

    @Override public Element addClass(String className) {
        if (className != null) HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_ADD_CLASS, className);
        return this;
    }

    @Override public Element removeClass(String className) {
        if (className != null) HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_REMOVE_CLASS, className);
        return this;
    }

    @Override public Element toggleClass(String className) {
        if (className != null) HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_TOGGLE_CLASS, className);
        return this;
    }

    @Override public String val() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_VAL, "", "");
    }

    @Override public Element val(String value) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_VAL, value == null ? "" : value, "");
        return this;
    }

    // ---- Attributes

    @Override public String attr(String attributeKey) {
        if (attributeKey == null) return "";
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_ATTR, attributeKey, "");
    }

    @Override public String absUrl(String attributeKey) {
        if (attributeKey == null) return "";
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_ABS_URL, attributeKey, "");
    }

    @Override public boolean hasAttr(String attributeKey) {
        return attributeKey != null && HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_HAS_ATTR, attributeKey) == 1;
    }

    @Override public Element attr(String attributeKey, String attributeValue) {
        if (attributeKey != null) {
            HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_ATTR, attributeKey, attributeValue == null ? "" : attributeValue);
        }
        return this;
    }

    @Override public Element attr(String attributeKey, boolean attributeValue) {
        if (attributeValue) return attr(attributeKey, "");
        return removeAttr(attributeKey);
    }

    @Override public Element removeAttr(String attributeKey) {
        if (attributeKey != null) HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_REMOVE_ATTR, attributeKey);
        return this;
    }

    @Override public Attributes attributes() {
        return NativeJsoup.attributes(docId, nodeId);
    }

    @Override protected boolean hasAttributes() {
        return attributes().size() > 0;
    }

    @Override public int attributesSize() {
        return attributes().size();
    }

    @Override public Map<String, String> dataset() {
        return attributes().dataset();
    }

    // ---- Text, Data, HTML

    @Override public String text() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_TEXT, "", "");
    }

    @Override public String ownText() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_OWN_TEXT, "", "");
    }

    @Override public String wholeText() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_WHOLE_TEXT, "", "");
    }

    @Override public String wholeOwnText() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_WHOLE_OWN_TEXT, "", "");
    }

    @Override public boolean hasText() {
        return HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_HAS_TEXT, "") == 1;
    }

    @Override public Element text(String text) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_TEXT, text == null ? "" : text, "");
        return this;
    }

    @Override public String data() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_DATA, "", "");
    }

    @Override public String html() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_INNER_HTML, "", "");
    }

    @Override public Element html(String html) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_SET_HTML, html == null ? "" : html, "");
        return this;
    }

    @Override public String outerHtml() {
        return NativeJsoup.strOp(docId, nodeId, NativeJsoup.STR_OUTER_HTML, "", "");
    }

    @Override public String toString() {
        return outerHtml();
    }

    // ---- CSS Selection & Tree Traversal

    @Override public Elements select(String cssQuery) {
        return NativeJsoup.select(doc, docId, nodeId, cssQuery, this);
    }

    @Override public Element selectFirst(String cssQuery) {
        return NativeJsoup.selectFirst(doc, docId, nodeId, cssQuery);
    }

    @Override public Element expectFirst(String cssQuery) {
        Element el = selectFirst(cssQuery);
        if (el == null) throw new IllegalArgumentException("No elements matched the query '" + cssQuery + "'");
        return el;
    }

    @Override public boolean is(String cssQuery) {
        return NativeJsoup.is(doc, docId, nodeId, cssQuery);
    }

    @Override public Element closest(String cssQuery) {
        return NativeJsoup.closest(doc, docId, nodeId, cssQuery);
    }

    @Override public Elements children() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_CHILDREN, "");
    }

    @Override public Element child(int index) {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_CHILD_AT, Integer.toString(index));
        if (id < 0) throw new IndexOutOfBoundsException("Index: " + index);
        return NativeJsoup.wrapElement(doc, id);
    }

    @Override public int childrenSize() {
        int n = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_CHILDREN_SIZE, "");
        return n < 0 ? 0 : n;
    }

    @Override public int childNodeSize() {
        int n = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_CHILD_NODE_SIZE, "");
        return n < 0 ? 0 : n;
    }

    @Override public List<Node> childNodes() {
        return NativeJsoup.childNodes(doc, docId, nodeId);
    }

    @Override public List<Node> childNodesCopy() {
        return NativeJsoup.childNodes(doc, docId, nodeId);
    }

    @Override public Node childNode(int index) {
        return childNodes().get(index);
    }

    @Override public List<TextNode> textNodes() {
        return NativeJsoup.textNodes(doc, docId, nodeId);
    }

    @Override public List<DataNode> dataNodes() {
        return NativeJsoup.dataNodes(doc, docId, nodeId);
    }

    @Override public Element firstElementChild() {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_CHILD_AT, "0");
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : null;
    }

    @Override public Element lastElementChild() {
        int sz = childrenSize();
        return sz > 0 ? child(sz - 1) : null;
    }

    @Override public Element nextElementSibling() {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_NEXT_ELEM_SIB, "");
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : null;
    }

    @Override public Element previousElementSibling() {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_PREV_ELEM_SIB, "");
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : null;
    }

    @Override public Elements nextElementSiblings() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_NEXT_ELEM_SIBS, "");
    }

    @Override public Elements previousElementSiblings() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_PREV_ELEM_SIBS, "");
    }

    @Override public Elements siblingElements() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_SIBLING_ELEMS, "");
    }

    @Override public Elements parents() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_PARENTS, "");
    }

    @Override public Node nextSibling() {
        return NativeJsoup.siblingNode(doc, docId, nodeId, true);
    }

    @Override public Node previousSibling() {
        return NativeJsoup.siblingNode(doc, docId, nodeId, false);
    }

    @Override public int elementSiblingIndex() {
        int i = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_ELEM_SIB_INDEX, "");
        return i < 0 ? 0 : i;
    }

    @Override public Element firstElementSibling() {
        Element p = nativeParent();
        return p != null ? p.firstElementChild() : this;
    }

    @Override public Element lastElementSibling() {
        Element p = nativeParent();
        return p != null ? p.lastElementChild() : this;
    }

    @Override public Element getElementById(String id) {
        if (id == null) return null;
        int found = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_GET_BY_ID, id);
        return found >= 0 ? NativeJsoup.wrapElement(doc, found) : null;
    }

    @Override public Elements getElementsByTag(String tagName) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_BY_TAG, tagName == null ? "" : tagName);
    }

    @Override public Elements getElementsByClass(String className) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_BY_CLASS, className == null ? "" : className);
    }

    @Override public Elements getElementsByAttribute(String key) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_BY_ATTR, key == null ? "" : key);
    }

    @Override public Elements getElementsByAttributeValue(String key, String value) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_BY_ATTR_VAL,
                (key == null ? "" : key) + "\u001f" + (value == null ? "" : value));
    }

    @Override public Elements getElementsContainingText(String searchText) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_CONTAINING_TEXT, searchText == null ? "" : searchText);
    }

    @Override public Elements getElementsContainingOwnText(String searchText) {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_CONTAINING_OWN_TEXT, searchText == null ? "" : searchText);
    }

    @Override public Elements getAllElements() {
        return NativeJsoup.idsOp(doc, docId, nodeId, NativeJsoup.IDS_ALL_ELEMENTS, "");
    }

    // ---- In-arena Mutations

    @Override public void remove() {
        HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_REMOVE, "");
    }

    @Override public Element empty() {
        HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_EMPTY, "");
        return this;
    }

    @Override public Node unwrap() {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_UNWRAP, "");
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : null;
    }

    @Override public Element append(String html) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_APPEND_HTML, html == null ? "" : html, "");
        return this;
    }

    @Override public Element prepend(String html) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_PREPEND_HTML, html == null ? "" : html, "");
        return this;
    }

    @Override public Element before(String html) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_BEFORE_HTML, html == null ? "" : html, "");
        return this;
    }

    @Override public Element after(String html) {
        HostNative.htmlStr(docId, nodeId, NativeJsoup.STR_AFTER_HTML, html == null ? "" : html, "");
        return this;
    }

    @Override public Element appendText(String text) {
        if (text != null && !text.isEmpty()) {
            append(Entities.escape(text));
        }
        return this;
    }

    @Override public Element prependText(String text) {
        if (text != null && !text.isEmpty()) {
            prepend(Entities.escape(text));
        }
        return this;
    }

    @Override public Element appendElement(String tagName) {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_APPEND_ELEMENT, tagName == null ? "div" : tagName);
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : super.appendElement(tagName);
    }

    @Override public Element prependElement(String tagName) {
        int id = HostNative.htmlInt(docId, nodeId, NativeJsoup.INT_PREPEND_ELEMENT, tagName == null ? "div" : tagName);
        return id >= 0 ? NativeJsoup.wrapElement(doc, id) : super.prependElement(tagName);
    }

    // ---- Fallback Materialization for exotic Jsoup ops (Evaluator, XPath, NodeVisitor, Node insertion)

    @Override public Elements select(Evaluator evaluator) {
        return NativeJsoup.materialize(doc, docId, nodeId).select(evaluator);
    }

    @Override public Element selectFirst(Evaluator evaluator) {
        return NativeJsoup.materialize(doc, docId, nodeId).selectFirst(evaluator);
    }

    @Override public boolean is(Evaluator evaluator) {
        return NativeJsoup.materialize(doc, docId, nodeId).is(evaluator);
    }

    @Override public Element closest(Evaluator evaluator) {
        return NativeJsoup.materialize(doc, docId, nodeId).closest(evaluator);
    }

    @Override public Elements selectXpath(String xpath) {
        return NativeJsoup.materialize(doc, docId, nodeId).selectXpath(xpath);
    }

    @Override public Element traverse(NodeVisitor nodeVisitor) {
        return NativeJsoup.materialize(doc, docId, nodeId).traverse(nodeVisitor);
    }

    @Override public Element filter(NodeFilter nodeFilter) {
        return NativeJsoup.materialize(doc, docId, nodeId).filter(nodeFilter);
    }

    @Override public Element appendChild(Node child) {
        if (child != null) append(child.outerHtml());
        return this;
    }

    @Override public Element prependChild(Node child) {
        if (child != null) prepend(child.outerHtml());
        return this;
    }

    @Override public Element before(Node node) {
        if (node != null) before(node.outerHtml());
        return this;
    }

    @Override public Element after(Node node) {
        if (node != null) after(node.outerHtml());
        return this;
    }

    @Override public Element appendChildren(Collection<? extends Node> children) {
        if (children != null) for (Node n : children) appendChild(n);
        return this;
    }

    @Override public void replaceWith(Node in) {
        if (in != null) {
            before(in.outerHtml());
            remove();
        }
    }

    @Override public Element clone() {
        return NativeJsoup.materialize(doc, docId, nodeId);
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NativeElement)) return false;
        NativeElement other = (NativeElement) o;
        return this.docId == other.docId && this.nodeId == other.nodeId;
    }

    @Override public int hashCode() {
        return docId * 31 + nodeId;
    }
}
