package android.webkit;

import eu.kanade.tachiyomi.network.NetworkHelper;
import java.util.List;
import okhttp3.Cookie;
import okhttp3.HttpUrl;

/**
 * Android's cookie store for web views, backed here by the cookie jar of the module's network client: a cookie an
 * extension sets with setCookie is sent with its later requests, and getCookie shows what the sites have set.
 * (The app's own cookie store is separate: cookies of the module live in the module.)
 */
public class CookieManager {
    private static final CookieManager INSTANCE = new CookieManager();
    private boolean accept = true;

    private CookieManager() {}

    public void setAcceptThirdPartyCookies(WebView view, boolean accept) {}
    public static CookieManager getInstance() { return INSTANCE; }

    public synchronized void setAcceptCookie(boolean accept) { this.accept = accept; }
    public synchronized boolean acceptCookie() { return accept; }
    public void setAcceptThirdPartyCookies(Object webView, boolean accept) {}

    public void setCookie(String url, String value) {
        HttpUrl u = url == null ? null : HttpUrl.parse(url);
        Cookie c = u == null || value == null ? null : Cookie.parse(u, value);
        if (c != null) NetworkHelper.getInstance().getCookieJar().saveFromResponse(u, java.util.Collections.singletonList(c));
    }

    public void setCookie(String url, String value, ValueCallback<Boolean> callback) {
        setCookie(url, value);
        if (callback != null) callback.onReceiveValue(Boolean.TRUE);
    }

    public String getCookie(String url) {
        HttpUrl u = url == null ? null : HttpUrl.parse(url);
        if (u == null) return null;
        List<Cookie> cookies = NetworkHelper.getInstance().getCookieJar().loadForRequest(u);
        if (cookies.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (Cookie c : cookies) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(c.name()).append('=').append(c.value());
        }
        return sb.toString();
    }

    public boolean hasCookies() { return !NetworkHelper.getInstance().getCookieJar().loadAll().isEmpty(); }

    public void removeAllCookies(ValueCallback<Boolean> callback) {
        boolean had = hasCookies();
        NetworkHelper.getInstance().getCookieJar().clear();
        if (callback != null) callback.onReceiveValue(had);
    }

    public void removeAllCookie() { NetworkHelper.getInstance().getCookieJar().clear(); }
    public void removeSessionCookies(ValueCallback<Boolean> callback) { if (callback != null) callback.onReceiveValue(Boolean.FALSE); }
    public void removeExpiredCookie() {}
    public void flush() {}
}
