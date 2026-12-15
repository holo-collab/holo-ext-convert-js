package android.webkit;

import android.content.Context;
import java.util.HashMap;
import java.util.Map;

/**
 * A web view for the usual extension use: load a page and watch the requests it makes (to catch a video address), or run a
 * script in it. A module has no browser. The calls go to probe.WebViewHost, which asks the app (the proposed web view
 * host call) when the app has one; today it has none, so loadUrl and evaluateJavascript fail with a clear text.
 * The self-test sets a test double.
 */
public class WebView extends android.view.View {
    private final WebSettings settings = new WebSettings();
    private WebViewClient client = new WebViewClient();
    private String url;
    private boolean destroyed;

    public WebView(Context context) {}

    public static ClassLoader getWebViewClassLoader() { return WebView.class.getClassLoader(); }
    public static android.content.pm.PackageInfo getCurrentWebViewPackage() { return new android.content.pm.PackageInfo(); }

    public abstract static class VisualStateCallback {
        public VisualStateCallback() {}
        public abstract void onComplete(long requestId);
    }

    public void postVisualStateCallback(long requestId, VisualStateCallback callback) {
        if (callback != null) callback.onComplete(requestId);
    }

    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient client) { this.client = client == null ? new WebViewClient() : client; }
    public WebViewClient getWebViewClient() { return client; }
    public void setWebChromeClient(WebChromeClient client) {}
    public String getUrl() { return url; }
    public String getOriginalUrl() { return url; }
    public void stopLoading() {}
    public void destroy() { destroyed = true; }
    public void clearCache(boolean includeDiskFiles) {}
    public void clearHistory() {}
    public void onPause() {}
    public void onResume() {}
    public void addJavascriptInterface(Object object, String name) { probe.WebViewHost.interfaces.put(name, object); }
    public void removeJavascriptInterface(String name) { probe.WebViewHost.interfaces.remove(name); }

    public void loadUrl(String url) { loadUrl(url, new HashMap<String, String>()); }

    public void loadUrl(String url, Map<String, String> headers) {
        if (destroyed) return;
        this.url = url;
        probe.WebViewHost.load(this, url, headers, settings.getUserAgentString(), client);
    }

    public void loadDataWithBaseURL(String baseUrl, String data, String mimeType, String encoding, String historyUrl) {
        if (destroyed) return;
        this.url = baseUrl;
        if (probe.WebViewHost.engine == null) {
            if (data == null || !data.toLowerCase(java.util.Locale.ROOT).contains("<script")) {
                client.onPageFinished(this, baseUrl == null ? "" : baseUrl);
                return;
            }
            throw probe.WebViewHost.needsPerson(baseUrl);
        }
        client.onPageFinished(this, baseUrl == null ? "" : baseUrl);
    }

    public void evaluateJavascript(String script, ValueCallback<String> callback) {
        if (probe.WebViewHost.engine == null) {
            String localResult = probe.WebViewHost.tryEvalLocalStorage(this.url, script);
            if (localResult != null) {
                if (callback != null) callback.onReceiveValue(localResult);
                return;
            }
        }
        String result = probe.WebViewHost.evaluate(script);
        if (callback != null) callback.onReceiveValue(result);
    }
}
