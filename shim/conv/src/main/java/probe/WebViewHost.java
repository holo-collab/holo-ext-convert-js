package probe;

import java.util.HashMap;
import java.util.Map;

/**
 * The one place a web view goes through. [engine] is null in a module today: the app has no web view call, so loadUrl
 * fails with the text below. With an engine, the page's requests are shown to the extension's WebViewClient the way a
 * real web view would (onPageStarted is not offered: it carries a Bitmap), then onPageFinished.
 */
public final class WebViewHost {
    public static WebViewEngine engine;
    public static final Map<String, Object> interfaces = new HashMap<>();
    public static final String UNAVAILABLE = "web view is not available: the app does not provide one for modules yet";

    /** The page a module wanted to show in a web view when the app has none: the app shows it to the person (see [needsPerson]). */
    public static String challengeUrl;
    private static String lastUrl;
    private static final java.util.Set<String> asked = new java.util.HashSet<>();
    private static final Map<String, Map<String, String>> localStorageByOrigin = new HashMap<>();

    private WebViewHost() {}

    private static String originOf(String url) {
        if (url == null) return "";
        int slash = url.indexOf('/', 8);
        return (slash < 0 ? url : url.substring(0, slash)).toLowerCase();
    }

    private static String parseJsString(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.length() < 2) return null;
        if (s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            try {
                Object parsed = JsHostJson.parse(s);
                return parsed == null ? null : String.valueOf(parsed);
            } catch (Throwable ignored) {
                return null;
            }
        }
        if (s.charAt(0) == '\'' && s.charAt(s.length() - 1) == '\'') {
            StringBuilder out = new StringBuilder();
            for (int i = 1; i < s.length() - 1; i++) {
                char c = s.charAt(i);
                if (c == '\\' && i + 1 < s.length() - 1) {
                    char n = s.charAt(++i);
                    if (n == 'n') out.append('\n');
                    else if (n == 'r') out.append('\r');
                    else if (n == 't') out.append('\t');
                    else out.append(n);
                } else {
                    out.append(c);
                }
            }
            return out.toString();
        }
        return null;
    }

    private static int findTopComma(String args) {
        char quote = 0;
        for (int i = 0; i < args.length(); i++) {
            char c = args.charAt(i);
            if (quote != 0) {
                if (c == '\\') { i++; continue; }
                if (c == quote) quote = 0;
            } else {
                if (c == '"' || c == '\'') quote = c;
                else if (c == ',') return i;
            }
        }
        return -1;
    }

    /**
     * Handles simple in-memory localStorage expressions for extensions that load a blank origin document
     * via loadDataWithBaseURL solely to read/write localStorage. Returns null if not recognized.
     */
    public static String tryEvalLocalStorage(String url, String script) {
        if (script == null) return null;
        String s = script.trim();
        while (s.endsWith(";")) s = s.substring(0, s.length() - 1).trim();
        if (s.startsWith("window.")) s = s.substring("window.".length()).trim();
        if (!s.startsWith("localStorage.")) return null;
        String call = s.substring("localStorage.".length()).trim();
        int open = call.indexOf('(');
        if (open < 0 || !call.endsWith(")")) return null;
        String method = call.substring(0, open).trim();
        String args = call.substring(open + 1, call.length() - 1).trim();
        String origin = originOf(url);
        Map<String, String> store = localStorageByOrigin.get(origin);
        if ("getItem".equals(method)) {
            String key = parseJsString(args);
            if (key == null) return null;
            return JsHostJson.write(store == null ? null : store.get(key));
        }
        if ("setItem".equals(method)) {
            int comma = findTopComma(args);
            if (comma < 0) return null;
            String key = parseJsString(args.substring(0, comma));
            String val = parseJsString(args.substring(comma + 1));
            if (key == null || val == null) return null;
            if (store == null) {
                store = new HashMap<>();
                localStorageByOrigin.put(origin, store);
            }
            store.put(key, val);
            return "null";
        }
        if ("removeItem".equals(method)) {
            String key = parseJsString(args);
            if (key == null) return null;
            if (store != null) store.remove(key);
            return "null";
        }
        if ("clear".equals(method) && args.isEmpty()) {
            if (store != null) store.clear();
            return "null";
        }
        return null;
    }

    /**
     * No hidden web view and nothing that passes a check on its own: an extension that loads its site in a web view
     * (to earn a cookie) gets an error carrying the tag the app turns into its "Site needs a browser check" card; the
     * person opens the page in the visible web view, and the cookies and identity that come back are sent with the
     * extension's later requests.
     */
    public static IllegalStateException needsPerson(String url) {
        String u = url == null ? "" : url;
        if (!u.startsWith("https://") && !u.startsWith("http://")) u = lastUrl == null ? "" : lastUrl;
        if (u.isEmpty()) return new IllegalStateException(UNAVAILABLE);
        // Once per site while the module lives: after the person has done the check, the same request must not ask again
        // (an extension that only wants to watch a page's requests would otherwise loop); it then gets the plain refusal.
        String site = u.indexOf('/', 8) < 0 ? u : u.substring(0, u.indexOf('/', 8));
        if (!asked.add(site.toLowerCase())) return new IllegalStateException(UNAVAILABLE);
        challengeUrl = u;
        return tagged(u);
    }

    /** The error the app turns into its browser-check card. */
    public static IllegalStateException tagged(String url) {
        return new IllegalStateException("HOLO_BROWSER_CHALLENGE " + JsHostJson.write(url));
    }

    public static void load(android.webkit.WebView view, String url, Map<String, String> headers, String userAgent, android.webkit.WebViewClient client) {
        lastUrl = url;
        if (engine == null) throw needsPerson(url);
        Object parsed = JsHostJson.parse(engine.load(url, headers, userAgent, true));
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (!Boolean.TRUE.equals(m.get("ok"))) {
            client.onReceivedError(view, -1, String.valueOf(m.get("error")), url);
            return;
        }
        java.util.List<?> reqs = (java.util.List<?>) m.get("requests");
        if (reqs != null) {
            for (Object o : reqs) {
                final Map<?, ?> r = (Map<?, ?>) o;
                final String ru = String.valueOf(r.get("url"));
                final Map<String, String> hs = new HashMap<>();
                Object h = r.get("headers");
                if (h instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) h).entrySet()) hs.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                final boolean main = Boolean.TRUE.equals(r.get("mainFrame"));
                final String method = r.get("method") == null ? "GET" : String.valueOf(r.get("method"));
                android.webkit.WebResourceRequest req = new android.webkit.WebResourceRequest() {
                    public android.net.Uri getUrl() { return android.net.Uri.parse(ru); }
                    public boolean isForMainFrame() { return main; }
                    public boolean hasGesture() { return false; }
                    public String getMethod() { return method; }
                    public Map<String, String> getRequestHeaders() { return hs; }
                };
                client.onLoadResource(view, ru);
                client.shouldInterceptRequest(view, req);
            }
        }
        client.onPageFinished(view, m.get("finalUrl") == null ? url : String.valueOf(m.get("finalUrl")));
    }

    public static String evaluate(String script) {
        if (engine == null) throw needsPerson(null);
        Object parsed = JsHostJson.parse(engine.evaluate(script));
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (!Boolean.TRUE.equals(m.get("ok"))) throw new IllegalStateException(String.valueOf(m.get("error")));
        Object v = m.get("value");
        return v == null ? "null" : JsHostJson.write(v);
    }
}
