package android.net;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** android.net.Uri for web addresses (scheme://authority/path?query#fragment), kept as the encoded text: readers
 *  decode on request, the Builder encodes what it is given. Opaque addresses (mailto:...) are held as a path. */
public class Uri {
    private final String scheme;      // null when relative
    private final String authority;   // as written (user@host:port), null when absent
    private final String path;        // encoded, "" when absent
    private final String query;       // encoded, null when absent
    private final String fragment;    // encoded, null when absent

    private Uri(String scheme, String authority, String path, String query, String fragment) {
        this.scheme = scheme; this.authority = authority; this.path = path == null ? "" : path; this.query = query; this.fragment = fragment;
    }

    public static Uri parse(String s) {
        String rest = s;
        String frag = null, q = null, sch = null, auth = null;
        int h = rest.indexOf('#');
        if (h >= 0) { frag = rest.substring(h + 1); rest = rest.substring(0, h); }
        int qm = rest.indexOf('?');
        if (qm >= 0) { q = rest.substring(qm + 1); rest = rest.substring(0, qm); }
        int colon = rest.indexOf(':');
        if (colon > 0) {
            boolean ok = true;
            for (int i = 0; i < colon && ok; i++) {
                char c = rest.charAt(i);
                ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (i > 0 && ((c >= '0' && c <= '9') || c == '+' || c == '-' || c == '.'));
            }
            if (ok) { sch = rest.substring(0, colon); rest = rest.substring(colon + 1); }
        }
        if (rest.startsWith("//")) {
            int end = rest.indexOf('/', 2);
            if (end < 0) end = rest.length();
            auth = rest.substring(2, end);
            rest = rest.substring(end);
        }
        return new Uri(sch, auth, rest, q, frag);
    }

    /** file:// address of a file: the path with everything but letters, digits, "/" and "-_.!~*'()" encoded. */
    public static Uri fromFile(java.io.File file) {
        String path = file.getAbsolutePath();
        return new Uri("file", "", encode(path, "/"), null, null);
    }

    /** Percent-encodes everything except letters, digits and "-_.!~*'()" (as Android's Uri.encode). */
    public static String encode(String s) { return encode(s, null); }
    public static String encode(String s, String allow) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xff);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || "-_.!~*'()".indexOf(c) >= 0
                    || (allow != null && allow.indexOf(c) >= 0)) {
                sb.append(c);
            } else {
                sb.append('%').append("0123456789ABCDEF".charAt((c >> 4) & 15)).append("0123456789ABCDEF".charAt(c & 15));
            }
        }
        return sb.toString();
    }

    /** Percent-decoding as Android's Uri.decode: bad escapes are kept as they are; '+' stays a plus. */
    public static String decode(String s) { return decode(s, false); }

    private static String decode(String s, boolean plusIsSpace) {
        if (s == null) return null;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] in = s.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < in.length; i++) {
            int c = in[i] & 0xff;
            if (c == '%' && i + 2 < in.length + 0 && hex(in[i + 1]) >= 0 && hex(in[i + 2]) >= 0) {
                out.write(hex(in[i + 1]) * 16 + hex(in[i + 2]));
                i += 2;
            } else if (plusIsSpace && c == '+') {
                out.write(' ');
            } else {
                out.write(c);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static int hex(int b) {
        if (b >= '0' && b <= '9') return b - '0';
        if (b >= 'a' && b <= 'f') return b - 'a' + 10;
        if (b >= 'A' && b <= 'F') return b - 'A' + 10;
        return -1;
    }

    public String getScheme() { return scheme; }
    public String getAuthority() { return authority == null ? null : decode(authority); }
    public String getEncodedAuthority() { return authority; }
    public boolean isAbsolute() { return scheme != null; }
    public boolean isRelative() { return scheme == null; }
    public boolean isHierarchical() { return true; }

    private String hostPort() {
        if (authority == null) return null;
        String a = authority;
        int at = a.lastIndexOf('@');
        return at >= 0 ? a.substring(at + 1) : a;
    }

    public String getUserInfo() {
        if (authority == null) return null;
        int at = authority.lastIndexOf('@');
        return at >= 0 ? decode(authority.substring(0, at)) : null;
    }

    public String getHost() {
        String hp = hostPort();
        if (hp == null) return null;
        if (hp.startsWith("[")) { int e = hp.indexOf(']'); return e > 0 ? hp.substring(0, e + 1) : hp; }
        int c = hp.lastIndexOf(':');
        return c >= 0 ? hp.substring(0, c) : hp;
    }

    public int getPort() {
        String hp = hostPort();
        if (hp == null) return -1;
        int c = hp.lastIndexOf(':');
        if (c < 0 || hp.indexOf(']') > c) return -1;
        try { return Integer.parseInt(hp.substring(c + 1)); } catch (NumberFormatException e) { return -1; }
    }

    public String getPath() { return decode(path); }
    public String getEncodedPath() { return path; }
    public String getQuery() { return decode(query); }
    public String getEncodedQuery() { return query; }
    public String getFragment() { return decode(fragment); }
    public String getEncodedFragment() { return fragment; }

    public List<String> getPathSegments() {
        List<String> out = new ArrayList<>();
        for (String p : path.split("/")) if (!p.isEmpty()) out.add(decode(p));
        return out;
    }

    public String getLastPathSegment() {
        List<String> s = getPathSegments();
        return s.isEmpty() ? null : s.get(s.size() - 1);
    }

    public Set<String> getQueryParameterNames() {
        Set<String> out = new LinkedHashSet<>();
        if (query == null) return out;
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            out.add(decode(eq < 0 ? pair : pair.substring(0, eq), true));
        }
        return out;
    }

    public List<String> getQueryParameters(String key) {
        List<String> out = new ArrayList<>();
        if (query == null) return out;
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = decode(eq < 0 ? pair : pair.substring(0, eq), true);
            if (k.equals(key)) out.add(eq < 0 ? "" : decode(pair.substring(eq + 1), true));
        }
        return out;
    }

    public String getQueryParameter(String key) {
        List<String> v = getQueryParameters(key);
        return v.isEmpty() ? null : v.get(0);
    }

    public boolean getBooleanQueryParameter(String key, boolean defaultValue) {
        String v = getQueryParameter(key);
        if (v == null) return defaultValue;
        v = v.toLowerCase();
        return !"false".equals(v) && !"0".equals(v);
    }

    public Builder buildUpon() { return new Builder().scheme(scheme).encodedAuthority(authority).encodedPath(path).encodedQuery(query).encodedFragment(fragment); }

    public static Uri withAppendedPath(Uri base, String pathSegment) { return base.buildUpon().appendEncodedPath(pathSegment).build(); }

    @Override public String toString() {
        StringBuilder sb = new StringBuilder();
        if (scheme != null) sb.append(scheme).append(':');
        if (authority != null) sb.append("//").append(authority);
        sb.append(path);
        if (query != null) sb.append('?').append(query);
        if (fragment != null) sb.append('#').append(fragment);
        return sb.toString();
    }

    @Override public boolean equals(Object o) { return o instanceof Uri && o.toString().equals(toString()); }
    @Override public int hashCode() { return toString().hashCode(); }

    public static final class Builder {
        private String scheme, authority, path = "", query, fragment;

        public Builder() {}

        public Builder scheme(String scheme) { this.scheme = scheme; return this; }
        public Builder authority(String authority) { this.authority = authority == null ? null : encode(authority, "@:[]"); return this; }
        public Builder encodedAuthority(String authority) { this.authority = authority; return this; }
        public Builder path(String path) { this.path = path == null ? "" : encode(path, "/"); return this; }
        public Builder encodedPath(String path) { this.path = path == null ? "" : path; return this; }
        public Builder appendPath(String newSegment) { return appendEncodedPath(encode(newSegment)); }
        public Builder appendEncodedPath(String newSegment) {
            if (path.isEmpty()) path = "/" + newSegment;
            else if (path.endsWith("/")) path = path + newSegment;
            else path = path + "/" + newSegment;
            return this;
        }
        public Builder query(String query) { this.query = query == null ? null : encode(query, "=&"); return this; }
        public Builder encodedQuery(String query) { this.query = query; return this; }
        public Builder clearQuery() { this.query = null; return this; }
        public Builder appendQueryParameter(String key, String value) {
            String p = encode(key) + "=" + encode(value);
            query = query == null || query.isEmpty() ? p : query + "&" + p;
            return this;
        }
        public Builder fragment(String fragment) { this.fragment = fragment == null ? null : encode(fragment); return this; }
        public Builder encodedFragment(String fragment) { this.fragment = fragment; return this; }
        public Uri build() { return new Uri(scheme, authority, path, query, fragment); }
        @Override public String toString() { return build().toString(); }
    }
}
