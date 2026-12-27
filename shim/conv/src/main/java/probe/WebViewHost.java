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
     * Extracts pure inline `<script>` blocks from local HTML passed to `loadDataWithBaseURL`.
     * Returns null if any `<script>` tag loads an external `src` or references a challenge widget
     * (e.g. Turnstile/Cloudflare), so interactive browser checks continue to surface via [needsPerson].
     */
    public static String extractInlineScripts(String html) {
        if (html == null || html.isEmpty()) return null;
        String lower = html.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("challenges.cloudflare.com") || lower.contains("cf-turnstile") || lower.contains("hcaptcha.com") || lower.contains("recaptcha")) {
            return null;
        }
        StringBuilder out = new StringBuilder();
        int pos = 0;
        int count = 0;
        while (true) {
            int open = lower.indexOf("<script", pos);
            if (open < 0) break;
            int afterName = open + 7;
            if (afterName < lower.length()) {
                char ch = lower.charAt(afterName);
                if (ch != '>' && ch != ' ' && ch != '\t' && ch != '\n' && ch != '\r' && ch != '/') {
                    pos = afterName;
                    continue;
                }
            }
            int tagEnd = html.indexOf('>', open);
            if (tagEnd < 0) return null;
            String attrs = lower.substring(afterName, tagEnd);
            // Any external script tag requires a real browser / visible check.
            if (attrs.matches("(?s).*\\bsrc\\s*=.*")) return null;
            int close = lower.indexOf("</script", tagEnd + 1);
            if (close < 0) return null;
            int closeEnd = html.indexOf('>', close);
            if (closeEnd < 0) return null;
            String body = html.substring(tagEnd + 1, close);
            boolean isModule = attrs.matches("(?s).*\\btype\\s*=\\s*[\"']?module\\b.*");
            if (isModule) {
                body = stripTrailingExports(body);
                out.append("(function(){\n'use strict';\n").append(body).append("\n})();\n");
            } else {
                out.append(body).append("\n");
            }
            count++;
            pos = closeEnd + 1;
        }
        return count > 0 ? out.toString() : null;
    }

    private static String stripTrailingExports(String src) {
        if (src == null) return "";
        int end = src.length();
        while (end > 0) {
            char c = src.charAt(end - 1);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == ';') end--;
            else break;
        }
        if (end == 0 || src.charAt(end - 1) != '}') return src;
        int brace = src.lastIndexOf('{', end - 1);
        if (brace < 0) return src;
        String inside = src.substring(brace + 1, end - 1);
        if (inside.indexOf(';') >= 0 || inside.indexOf('{') >= 0 || inside.indexOf('}') >= 0) return src;
        int kwEnd = brace;
        while (kwEnd > 0) {
            char c = src.charAt(kwEnd - 1);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') kwEnd--;
            else break;
        }
        if (kwEnd >= 6 && "export".equals(src.substring(kwEnd - 6, kwEnd))) {
            int before = kwEnd - 6;
            if (before == 0 || !Character.isJavaIdentifierPart(src.charAt(before - 1))) {
                return src.substring(0, before);
            }
        }
        return src;
    }

    /**
     * Evaluates an expression against inline `<script>` blocks loaded via `loadDataWithBaseURL`
     * using the host's sandboxed JS engine (`holo.js_eval`), returning JSON text matching
     * `WebView.evaluateJavascript`'s contract.
     */
    public static String evalInlineScript(String baseUrl, String loadedScripts, String expr) {
        String u = (baseUrl == null || baseUrl.isEmpty()) ? "https://localhost/" : baseUrl;
        String origin = originOf(u);
        String protocol = u.startsWith("http://") ? "http:" : "https:";
        String host = "";
        int schemeIdx = u.indexOf("://");
        if (schemeIdx >= 0) {
            int hostStart = schemeIdx + 3;
            int hostEnd = u.indexOf('/', hostStart);
            host = hostEnd < 0 ? u.substring(hostStart) : u.substring(hostStart, hostEnd);
        }
        int colon = host.indexOf(':');
        String hostname = colon < 0 ? host : host.substring(0, colon);
        String pathname = "/";
        if (schemeIdx >= 0) {
            int pStart = u.indexOf('/', schemeIdx + 3);
            if (pStart >= 0) {
                int q = u.indexOf('?', pStart);
                pathname = q < 0 ? u.substring(pStart) : u.substring(pStart, q);
            }
        }
        String preamble = "(function(){\n"
            + "  if (typeof globalThis.window === 'undefined') globalThis.window = globalThis;\n"
            + "  if (typeof globalThis.self === 'undefined') globalThis.self = globalThis;\n"
            + "  if (typeof globalThis.setTimeout === 'undefined') globalThis.setTimeout = function(){ return 0; };\n"
            + "  if (typeof globalThis.clearTimeout === 'undefined') globalThis.clearTimeout = function(){};\n"
            + "  if (typeof globalThis.setInterval === 'undefined') globalThis.setInterval = function(){ return 0; };\n"
            + "  if (typeof globalThis.clearInterval === 'undefined') globalThis.clearInterval = function(){};\n"
            + "  if (typeof globalThis.console === 'undefined') globalThis.console = { log:function(){}, warn:function(){}, error:function(){}, debug:function(){}, info:function(){} };\n"
            + "  if (typeof globalThis.performance === 'undefined') globalThis.performance = { now:function(){ return Date.now(); } };\n"
            + "  if (typeof globalThis.addEventListener === 'undefined') globalThis.addEventListener = function(){};\n"
            + "  if (typeof globalThis.removeEventListener === 'undefined') globalThis.removeEventListener = function(){};\n"
            + "  if (typeof globalThis.location === 'undefined') globalThis.location = { href:" + JsHostJson.write(u)
            + ", origin:" + JsHostJson.write(origin) + ", protocol:" + JsHostJson.write(protocol)
            + ", host:" + JsHostJson.write(host) + ", hostname:" + JsHostJson.write(hostname)
            + ", pathname:" + JsHostJson.write(pathname) + ", search:'', hash:'' };\n"
            + "  if (typeof globalThis.navigator === 'undefined') globalThis.navigator = { userAgent:'Mozilla/5.0', appCodeName:'Mozilla', appName:'Netscape', product:'Gecko', platform:'Linux armv8l', language:'en-US', languages:['en-US'] };\n"
            + "  var _mkEl = function(){ return { style:{}, setAttribute:function(){}, getAttribute:function(){ return null; }, appendChild:function(){}, removeChild:function(){}, addEventListener:function(){}, removeEventListener:function(){}, querySelector:function(){ return null; }, querySelectorAll:function(){ return []; }, getElementsByTagName:function(){ return []; }, getContext:function(){ return null; } }; };\n"
            + "  if (typeof globalThis.document === 'undefined') globalThis.document = { location:globalThis.location, cookie:'', readyState:'complete', body:_mkEl(), head:_mkEl(), documentElement:_mkEl(), createElement:_mkEl, createTextNode:function(){ return {}; }, querySelector:function(){ return null; }, querySelectorAll:function(){ return []; }, getElementById:function(){ return null; }, getElementsByTagName:function(){ return []; }, getElementsByClassName:function(){ return []; }, addEventListener:function(){}, removeEventListener:function(){} };\n"
            + "  if (typeof globalThis.localStorage === 'undefined') { var _ls = Object.create(null); globalThis.localStorage = { getItem:function(k){ return Object.prototype.hasOwnProperty.call(_ls, k) ? _ls[k] : null; }, setItem:function(k,v){ _ls[k] = String(v); }, removeItem:function(k){ delete _ls[k]; }, clear:function(){ _ls = Object.create(null); } }; }\n"
            + "  if (typeof globalThis.sessionStorage === 'undefined') globalThis.sessionStorage = globalThis.localStorage;\n"
            + "  if (typeof globalThis.atob === 'undefined') { var _B = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'; globalThis.atob = function(inp){ var s = String(inp).replace(/\\s+/g,'').replace(/=+$/,''), o = '', b = 0, n = 0; for (var i = 0; i < s.length; i++) { var v = _B.indexOf(s.charAt(i)); if (v < 0) continue; b = (b << 6) | v; n += 6; if (n >= 8) { n -= 8; o += String.fromCharCode((b >> n) & 255); } } return o; }; }\n"
            + "  if (typeof globalThis.btoa === 'undefined') { var _BE = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'; globalThis.btoa = function(inp){ var s = String(inp), o = ''; for (var i = 0; i < s.length; i += 3) { var a = s.charCodeAt(i), b = i+1<s.length ? s.charCodeAt(i+1) : 0, c = i+2<s.length ? s.charCodeAt(i+2) : 0, n = (a<<16)|(b<<8)|c; o += _BE[(n>>18)&63] + _BE[(n>>12)&63] + (i+1<s.length ? _BE[(n>>6)&63] : '=') + (i+2<s.length ? _BE[n&63] : '='); } return o; }; }\n"
            + "  if (typeof globalThis.TextEncoder === 'undefined') { globalThis.TextEncoder = function(){}; globalThis.TextEncoder.prototype.encode = function(s){ var o = []; for (var i = 0; i < s.length; i++) { var c = s.charCodeAt(i); if (c < 0x80) o.push(c); else if (c < 0x800) o.push(0xc0|(c>>6), 0x80|(c&0x3f)); else if (c < 0xd800 || c >= 0xe000) o.push(0xe0|(c>>12), 0x80|((c>>6)&0x3f), 0x80|(c&0x3f)); else { i++; c = 0x10000+(((c&0x3ff)<<10)|(s.charCodeAt(i)&0x3ff)); o.push(0xf0|(c>>18), 0x80|((c>>12)&0x3f), 0x80|((c>>6)&0x3f), 0x80|(c&0x3f)); } } return new Uint8Array(o); }; }\n"
            + "})();\n";
        String combined = preamble + loadedScripts + "\n" + (expr == null ? "null" : expr);
        Object val = JsHost.eval(combined, "webview-inline.js");
        return JsHostJson.write(val);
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

    public static void clearAsked() {
        asked.clear();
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
