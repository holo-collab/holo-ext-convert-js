package org.jsoup.select;

import java.util.Collection;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.NativeDocument;
import org.jsoup.nodes.NativeElement;
import org.jsoup.nodes.NativeJsoup;
import probe.HostNative;

/**
 * Elements list returned by native Rust DOM queries; batches `select`, `not`, `is`, `next`, `prev`,
 * and `parents` into single native calls when elements belong to the same `NativeDocument`.
 */
public final class NativeElements extends Elements {
    private final NativeDocument doc;
    private final int docId;
    private int[] cachedIds;

    public NativeElements(NativeDocument doc, int docId, int[] ids, int capacity) {
        super(capacity);
        this.doc = doc;
        this.docId = docId;
        this.cachedIds = ids;
    }

    public void addInternal(Element el) {
        super.add(el);
    }

    @Override public boolean add(Element e) { cachedIds = null; return super.add(e); }
    @Override public void add(int index, Element e) { cachedIds = null; super.add(index, e); }
    @Override public boolean addAll(Collection<? extends Element> c) { cachedIds = null; return super.addAll(c); }
    @Override public boolean addAll(int i, Collection<? extends Element> c) { cachedIds = null; return super.addAll(i, c); }
    @Override public Element set(int index, Element e) { cachedIds = null; return super.set(index, e); }
    @Override public Element remove(int index) { cachedIds = null; return super.remove(index); }
    @Override public boolean remove(Object o) { cachedIds = null; return super.remove(o); }
    @Override public void clear() { cachedIds = null; super.clear(); }

    private int[] extractIds() {
        if (cachedIds != null && cachedIds.length == size()) return cachedIds;
        int n = size();
        int[] ids = new int[n];
        for (int i = 0; i < n; i++) {
            Element el = get(i);
            if (el instanceof NativeElement) {
                NativeElement ne = (NativeElement) el;
                if (ne.docId != docId) return null;
                ids[i] = ne.nodeId;
            } else if (el instanceof NativeDocument) {
                NativeDocument nd = (NativeDocument) el;
                if (nd.docId != docId) return null;
                ids[i] = 0;
            } else {
                return null;
            }
        }
        return ids;
    }

    @Override public Elements select(String query) {
        if (isEmpty()) return new Elements();
        int[] ids = extractIds();
        if (ids != null) {
            HostNative.JsIntArray res = HostNative.htmlIdsMulti(docId, ids, NativeJsoup.IDS_SELECT, query);
            if (res != null) return NativeJsoup.wrapIds(doc, res);
        }
        return super.select(query);
    }

    @Override public Element selectFirst(String cssQuery) {
        for (int i = 0, n = size(); i < n; i++) {
            Element found = get(i).selectFirst(cssQuery);
            if (found != null) return found;
        }
        return null;
    }

    @Override public Elements not(String query) {
        if (isEmpty()) return new Elements();
        int[] ids = extractIds();
        if (ids != null) {
            HostNative.JsIntArray res = HostNative.htmlIdsMulti(docId, ids, NativeJsoup.IDS_NOT_SELECTOR, query);
            if (res != null) return NativeJsoup.wrapIds(doc, res);
        }
        return super.not(query);
    }

    @Override public boolean is(String query) {
        for (int i = 0, n = size(); i < n; i++) {
            if (get(i).is(query)) return true;
        }
        return false;
    }

    @Override public Elements next() {
        return next(null);
    }

    @Override public Elements next(String query) {
        if (isEmpty()) return new Elements();
        int[] ids = extractIds();
        if (ids != null) {
            HostNative.JsIntArray res = HostNative.htmlIdsMulti(docId, ids, NativeJsoup.IDS_NEXT_MATCHING, query == null ? "" : query);
            if (res != null) return NativeJsoup.wrapIds(doc, res);
        }
        return query == null ? super.next() : super.next(query);
    }

    @Override public Elements prev() {
        return prev(null);
    }

    @Override public Elements prev(String query) {
        if (isEmpty()) return new Elements();
        int[] ids = extractIds();
        if (ids != null) {
            HostNative.JsIntArray res = HostNative.htmlIdsMulti(docId, ids, NativeJsoup.IDS_PREV_MATCHING, query == null ? "" : query);
            if (res != null) return NativeJsoup.wrapIds(doc, res);
        }
        return query == null ? super.prev() : super.prev(query);
    }

    @Override public Elements parents() {
        if (isEmpty()) return new Elements();
        int[] ids = extractIds();
        if (ids != null) {
            HostNative.JsIntArray res = HostNative.htmlIdsMulti(docId, ids, NativeJsoup.IDS_PARENTS, "");
            if (res != null) return NativeJsoup.wrapIds(doc, res);
        }
        return super.parents();
    }
}
