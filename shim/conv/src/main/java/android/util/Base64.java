package android.util;

/** Android's Base64 on top of java.util.Base64. */
public final class Base64 {
    public static final int DEFAULT = 0, NO_PADDING = 1, NO_WRAP = 2, CRLF = 4, URL_SAFE = 8, NO_CLOSE = 16;
    private Base64() {}

    public static String encodeToString(byte[] input, int flags) { return new String(encode(input, flags), java.nio.charset.StandardCharsets.US_ASCII); }
    public static String encodeToString(byte[] input, int offset, int len, int flags) { return new String(encode(input, offset, len, flags), java.nio.charset.StandardCharsets.US_ASCII); }
    public static byte[] encode(byte[] input, int flags) { return encode(input, 0, input.length, flags); }

    public static byte[] encode(byte[] input, int offset, int len, int flags) {
        byte[] part = java.util.Arrays.copyOfRange(input, offset, offset + len);
        java.util.Base64.Encoder e = (flags & URL_SAFE) != 0 ? java.util.Base64.getUrlEncoder() : java.util.Base64.getEncoder();
        if ((flags & NO_PADDING) != 0) e = e.withoutPadding();
        byte[] out = e.encode(part);
        if ((flags & NO_WRAP) != 0) return out;
        // Default wraps lines at 76 characters with "\n", and ends with one.
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < out.length; i += 76) {
            sb.append(new String(out, i, Math.min(76, out.length - i), java.nio.charset.StandardCharsets.US_ASCII)).append('\n');
        }
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }

    public static byte[] decode(String str, int flags) { return decode(str.getBytes(java.nio.charset.StandardCharsets.US_ASCII), flags); }
    public static byte[] decode(byte[] input, int flags) { return decode(input, 0, input.length, flags); }

    public static byte[] decode(byte[] input, int offset, int len, int flags) {
        StringBuilder sb = new StringBuilder();
        for (int i = offset; i < offset + len; i++) {
            char c = (char) (input[i] & 0xff);
            if (c != '\n' && c != '\r' && c != ' ' && c != '\t') sb.append(c);
        }
        String s = sb.toString();
        // Android accepts missing padding and either alphabet's characters when asked to; keep it simple.
        if ((flags & URL_SAFE) != 0) return java.util.Base64.getUrlDecoder().decode(s);
        try {
            return java.util.Base64.getDecoder().decode(s);
        } catch (IllegalArgumentException ex) {
            return java.util.Base64.getUrlDecoder().decode(s);
        }
    }
}
