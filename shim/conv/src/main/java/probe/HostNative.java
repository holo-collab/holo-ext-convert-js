package probe;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSByRef;
import org.teavm.jso.JSIndexer;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;

/** The whole host interface of the module: calls against global `holoHost` in JS. */
public final class HostNative {
    public static final boolean IS_JVM = System.getProperty("probe.jvm") != null;

    public interface JsIntArray extends JSObject {
        @JSProperty
        int getLength();

        @JSIndexer
        int get(int index);
    }

    private HostNative() {}

    /** Performs an HTTP request (encoded by Host.http); returns the length of the encoded response, -1 on network error. */
    @JSBody(params = {"req", "len"}, script = "return holoHost.http(req, len);")
    static native int http(@JSByRef byte[] req, int len);

    @JSBody(params = {"req"}, script = "return holoHost.http(req);")
    static native int httpStr(String req);

    @JSBody(params = {"req", "len"}, script = "return holoHost.jsEval(req, len);")
    static native int jsEval(@JSByRef byte[] req, int len);

    @JSBody(params = {"req", "len"}, script = "return holoHost.img(req, len);")
    static native int img(@JSByRef byte[] req, int len);

    /** Copies the last result produced by the host (response, pref value, command) into dst. */
    @JSBody(params = {"dst", "len"}, script = "holoHost.take(dst, len);")
    static native void take(@JSByRef byte[] dst, int len);

    @JSBody(params = {"key", "len"}, script = "return holoHost.prefGet(key, len);")
    static native int prefGet(@JSByRef byte[] key, int len);

    @JSBody(params = {"key", "klen", "value", "vlen"}, script = "holoHost.prefSet(key, klen, value, vlen);")
    private static native void prefSetBytes(@JSByRef byte[] key, int klen, @JSByRef byte[] value, int vlen);

    @JSBody(params = {"key", "klen"}, script = "holoHost.prefSet(key, klen, null, -1);")
    private static native void prefClear(@JSByRef byte[] key, int klen);

    /** vlen = -1 removes the key. */
    static void prefSet(byte[] key, int klen, byte[] value, int vlen) {
        if (value == null || vlen < 0) {
            prefClear(key, klen);
        } else {
            prefSetBytes(key, klen, value, vlen);
        }
    }

    @JSBody(params = {"msg", "len"}, script = "holoHost.log(msg, len);")
    static native void log(@JSByRef byte[] msg, int len);

    @JSBody(script = "return holoHost.nowMs();")
    private static native double nowMsDouble();

    static long nowMs() {
        return (long) nowMsDouble();
    }

    @JSBody(params = {"ms"}, script = "holoHost.sleepMs(ms);")
    static native void sleepMs(int ms);

    /** Blocks until the host has a command; returns its length, or -1 to stop. */
    @JSBody(script = "return holoHost.nextCmd();")
    static native int nextCmd();

    @JSBody(params = {"data", "len"}, script = "holoHost.result(data, len);")
    static native void result(@JSByRef byte[] data, int len);

    @JSBody(params = {"text"}, script = "holoHost.result(text);")
    static native void resultStr(String text);

    /** Fills dst with len random bytes; 0 when it worked. */
    @JSBody(params = {"dst", "len"}, script = "return holoHost.random(dst, len);")
    static native int random(@JSByRef byte[] dst, int len);

    // ---- Native Rust HTML5 DOM + CSS + UTF-8 acceleration (optional; falls back on older hosts)

    @JSBody(script = "return typeof holoHost !== 'undefined' && typeof holoHost.htmlParse === 'function';")
    private static native boolean hasHtmlJs();

    @JSBody(script = "return typeof holoHost !== 'undefined' && typeof holoHost.utf8Decode === 'function';")
    private static native boolean hasUtf8Js();

    public static boolean hasHtml() {
        return !IS_JVM && hasHtmlJs();
    }

    public static boolean hasUtf8() {
        return !IS_JVM && hasUtf8Js();
    }

    @JSBody(params = {"bytes", "off", "len", "baseUri", "flags"}, script = "return holoHost.htmlParse(bytes, off, len, baseUri, flags);")
    public static native int htmlParseBytes(@JSByRef byte[] bytes, int off, int len, String baseUri, int flags);

    @JSBody(params = {"html", "baseUri", "flags"}, script = "return holoHost.htmlParse(html, 0, -1, baseUri, flags);")
    public static native int htmlParseStr(String html, String baseUri, int flags);

    @JSBody(params = {"doc", "node", "op", "arg"}, script = "return holoHost.htmlInt(doc, node, op, arg);")
    public static native int htmlInt(int doc, int node, int op, String arg);

    @JSBody(params = {"doc", "node", "op", "arg"}, script = "return holoHost.htmlIds(doc, node, op, arg);")
    public static native JsIntArray htmlIds(int doc, int node, int op, String arg);

    @JSBody(params = {"doc", "nodes", "op", "arg"}, script = "return holoHost.htmlIds(doc, nodes, op, arg);")
    public static native JsIntArray htmlIdsMulti(int doc, @JSByRef int[] nodes, int op, String arg);

    @JSBody(params = {"doc", "node", "op", "arg1", "arg2"}, script = "return holoHost.htmlStr(doc, node, op, arg1, arg2);")
    public static native String htmlStr(int doc, int node, int op, String arg1, String arg2);

    @JSBody(params = {"bytes", "off", "len"}, script = "return holoHost.utf8Decode(bytes, off, len);")
    public static native String utf8Decode(@JSByRef byte[] bytes, int off, int len);

    @JSBody(params = {"s"}, script = "return s.toLowerCase();")
    public static native String jsLowerCase(String s);

    @JSBody(params = {"s"}, script = "return s.toUpperCase();")
    public static native String jsUpperCase(String s);
}
