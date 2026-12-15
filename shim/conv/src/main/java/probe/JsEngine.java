package probe;

/** Test seam for script answers; null in JsHost selects the native app host. Returns JSON text:
 *  {"ok":true,"value":<json>} or {"ok":false,"error":"..."}. */
public interface JsEngine {
    String eval(String script, String fileName);
}
