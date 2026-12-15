package probe;

/** What drives a page: the app, through a host call, once it has one (see WebViewHost). Answers are JSON text. */
public interface WebViewEngine {
    /** {"ok":true,"finalUrl":"...","requests":[{"url":"...","method":"GET","mainFrame":false,"headers":{"name":"value"}}]}
     *  or {"ok":false,"error":"..."}. The requests are the ones the page made while it loaded, in order. */
    String load(String url, java.util.Map<String, String> headers, String userAgent, boolean javaScript);

    /** {"ok":true,"value":<json>} or {"ok":false,"error":"..."}: the result of a script run in the loaded page. */
    String evaluate(String script);
}
