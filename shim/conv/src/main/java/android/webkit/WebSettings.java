package android.webkit;

/** Settings of a web view: kept, never used (see WebView). */
public class WebSettings {
    private String userAgent = "";
    private boolean javaScript;
    private boolean domStorage;
    private boolean loadWithOverviewMode;
    private boolean useWideViewPort;
    private int mixedContentMode;
    private boolean blockNetworkImage;
    private boolean javaScriptCanOpenWindowsAutomatically;

    public static String getDefaultUserAgent(android.content.Context context) { return eu.kanade.tachiyomi.network.NetworkHelper.Companion.getInstance().defaultUserAgentProvider(); }
    public void setJavaScriptEnabled(boolean on) { javaScript = on; }
    public boolean getJavaScriptEnabled() { return javaScript; }
    public void setDomStorageEnabled(boolean on) { domStorage = on; }
    public boolean getDomStorageEnabled() { return domStorage; }
    public void setDatabaseEnabled(boolean on) {}
    public void setLoadWithOverviewMode(boolean on) { loadWithOverviewMode = on; }
    public boolean getLoadWithOverviewMode() { return loadWithOverviewMode; }
    public void setUseWideViewPort(boolean on) { useWideViewPort = on; }
    public boolean getUseWideViewPort() { return useWideViewPort; }
    public void setMixedContentMode(int mode) { mixedContentMode = mode; }
    public int getMixedContentMode() { return mixedContentMode; }
    public void setBlockNetworkImage(boolean on) { blockNetworkImage = on; }
    public boolean getBlockNetworkImage() { return blockNetworkImage; }
    public void setLoadsImagesAutomatically(boolean on) {}
    public void setMediaPlaybackRequiresUserGesture(boolean on) {}
    public void setCacheMode(int mode) {}
    public void setAllowFileAccess(boolean on) {}
    public void setSupportMultipleWindows(boolean on) {}
    public void setJavaScriptCanOpenWindowsAutomatically(boolean flag) { javaScriptCanOpenWindowsAutomatically = flag; }
    public boolean getJavaScriptCanOpenWindowsAutomatically() { return javaScriptCanOpenWindowsAutomatically; }
    public void setUserAgentString(String ua) { userAgent = ua == null ? "" : ua; }
    public String getUserAgentString() { return userAgent; }
}
