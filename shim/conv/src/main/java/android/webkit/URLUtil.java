package android.webkit;

public final class URLUtil {
    private URLUtil() {}

    public static boolean isHttpUrl(String url) { return url != null && url.length() > 6 && url.substring(0, 7).equalsIgnoreCase("http://"); }
    public static boolean isHttpsUrl(String url) { return url != null && url.length() > 7 && url.substring(0, 8).equalsIgnoreCase("https://"); }
    public static boolean isNetworkUrl(String url) { return url != null && url.length() != 0 && (isHttpUrl(url) || isHttpsUrl(url)); }
    public static boolean isDataUrl(String url) { return url != null && url.startsWith("data:"); }
    public static boolean isFileUrl(String url) { return url != null && url.startsWith("file:"); }
    public static boolean isAssetUrl(String url) { return url != null && url.startsWith("file:///android_asset/"); }

    public static boolean isValidUrl(String url) {
        if (url == null || url.length() == 0) return false;
        return isHttpUrl(url) || isHttpsUrl(url) || isDataUrl(url) || isFileUrl(url) || url.startsWith("about:") || url.startsWith("javascript:") || url.startsWith("content:");
    }
}
