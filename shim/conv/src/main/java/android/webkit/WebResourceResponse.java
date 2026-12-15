package android.webkit;

public class WebResourceResponse {
    private final String mimeType;
    private final String encoding;
    private final java.io.InputStream data;

    public WebResourceResponse(String mimeType, String encoding, java.io.InputStream data) {
        this.mimeType = mimeType;
        this.encoding = encoding;
        this.data = data;
    }

    private int statusCode = 200;
    private String reasonPhrase = "OK";
    private java.util.Map<String, String> responseHeaders = new java.util.HashMap<>();

    public WebResourceResponse(String mimeType, String encoding, int statusCode, String reasonPhrase, java.util.Map<String, String> responseHeaders, java.io.InputStream data) {
        this(mimeType, encoding, data);
        this.statusCode = statusCode;
        this.reasonPhrase = reasonPhrase;
        if (responseHeaders != null) this.responseHeaders = responseHeaders;
    }

    public int getStatusCode() { return statusCode; }
    public String getReasonPhrase() { return reasonPhrase; }
    public java.util.Map<String, String> getResponseHeaders() { return responseHeaders; }
    public String getMimeType() { return mimeType; }
    public String getEncoding() { return encoding; }
    public java.io.InputStream getData() { return data; }
}
