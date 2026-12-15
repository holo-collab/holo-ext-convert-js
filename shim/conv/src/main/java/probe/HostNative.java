package probe;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSByRef;

/** The whole host interface of the module: calls against global `holoHost` in JS. */
final class HostNative {
    private HostNative() {}

    /** Performs an HTTP request (encoded by Host.http); returns the length of the encoded response, -1 on network error. */
    @JSBody(params = {"req", "len"}, script = "return holoHost.http(req, len);")
    static native int http(@JSByRef byte[] req, int len);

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

    /** Fills dst with len random bytes; 0 when it worked. */
    @JSBody(params = {"dst", "len"}, script = "return holoHost.random(dst, len);")
    static native int random(@JSByRef byte[] dst, int len);
}
