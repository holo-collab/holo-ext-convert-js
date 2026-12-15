package probe;

import java.nio.charset.StandardCharsets;
import app.cash.quickjs.QuickJsException;

/** Runtime script transport. Kept separate so modules without a script path need no import. */
public final class JsNative {
    private JsNative() {}

    static void log(String message) {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        HostNative.log(bytes, bytes.length);
    }

    public static String eval(String script, String fileName) {
        if (System.getProperty("probe.jvm") != null)
            throw new QuickJsException("js_eval is not available in the JVM reference host");
        String file = fileName == null || fileName.indexOf('\n') >= 0 || fileName.indexOf('\r') >= 0 ? "?" : fileName;
        byte[] request = (file + "\n" + script).getBytes(StandardCharsets.UTF_8);
        if (request.length > (4 << 20)) throw new QuickJsException("the script is larger than 4 MB");
        log("js_eval: request");
        int len = HostNative.jsEval(request, request.length);
        if (len < 0 || len > (1 << 20)) throw new QuickJsException("bad js_eval answer length");
        byte[] answer = new byte[len];
        if (len > 0) HostNative.take(answer, len);
        return new String(answer, StandardCharsets.UTF_8);
    }
}
