package probe;

import java.util.Locale;

/** Targets of the call-site rewrites done by scripts/Patcher.java (JDK methods TeaVM lacks). */
public final class Compat {
    private Compat() {}

    public static Locale forLanguageTag(String tag) {
        if (tag == null || tag.isEmpty() || tag.equals("und")) return Locale.ROOT;
        String[] p = tag.replace('_', '-').split("-");
        if (p.length == 1) return new Locale(p[0]);
        String region = "";
        for (int i = 1; i < p.length; i++) if (p[i].length() == 2 || (p[i].length() == 3 && Character.isDigit(p[i].charAt(0)))) { region = p[i]; break; }
        return new Locale(p[0], region);
    }

    public static String toLanguageTag(Locale l) {
        String lang = l.getLanguage().isEmpty() ? "und" : l.getLanguage();
        return l.getCountry().isEmpty() ? lang : lang + "-" + l.getCountry();
    }

    public static void setContextClassLoader(Thread t, ClassLoader cl) {}

    public static ClassLoader getContextClassLoader(Thread t) { return null; }

    public static Class<?> loadClass(ClassLoader cl, String name) throws ClassNotFoundException {
        throw new ClassNotFoundException(name);
    }

    /** Regular expression text as TeaVM's regex engine can read it. Its lookup of \p{N} (any number) always fails (the
     *  table has the entry as "N" while the lexer asks for "IsN"), so \p{N} and \pN become its three parts: written
     *  flat inside a character class ([^\p{L}\p{N}] -> [^\p{L}\p{Nd}\p{Nl}\p{No}]) and as a class of their own outside
     *  one. \P{N} outside a class becomes the negated class; inside a class it becomes a nested negated class (right
     *  in a plain class; inside a negated class TeaVM reads nesting the way Java 8 did, so that one case differs).
     *  Text without \p or \P is returned as it is. A backslash pair (an escaped backslash) is skipped as a unit. */
    public static String regexText(String re) {
        if (re == null || (re.indexOf("\\p") < 0 && re.indexOf("\\P") < 0)) return re;
        StringBuilder sb = new StringBuilder(re.length() + 16);
        int n = re.length();
        int depth = 0;
        for (int i = 0; i < n; i++) {
            char c = re.charAt(i);
            if (c == '[') { depth++; sb.append(c); continue; }
            if (c == ']') { if (depth > 0) depth--; sb.append(c); continue; }
            if (c != '\\' || i + 1 >= n) { sb.append(c); continue; }
            char d = re.charAt(i + 1);
            if ((d == 'p' || d == 'P') && i + 2 < n) {
                int skip = re.startsWith("{N}", i + 2) ? 4 : re.charAt(i + 2) == 'N' ? 2 : 0;
                if (skip > 0) {
                    String parts = "\\p{Nd}\\p{Nl}\\p{No}";
                    if (d == 'p') sb.append(depth > 0 ? parts : "[" + parts + "]");
                    else sb.append("[^").append(parts).append(']');
                    i += skip;
                    continue;
                }
            }
            sb.append(c).append(d);
            i++;
        }
        return sb.toString();
    }

    public static probe.holo.java.util.regex.Pattern regexCompile(String re) { return probe.holo.java.util.regex.Pattern.compile(re); }
    public static probe.holo.java.util.regex.Pattern regexCompile(String re, int flags) { return probe.holo.java.util.regex.Pattern.compile(re, flags); }
    public static boolean regexMatches(String s, String re) { return probe.holo.java.util.regex.Pattern.compile(re).matcher(s).matches(); }
    public static String regexReplaceAll(String s, String re, String with) { return probe.holo.java.util.regex.Pattern.compile(re).matcher(s).replaceAll(with); }
    public static String regexReplaceFirst(String s, String re, String with) { return probe.holo.java.util.regex.Pattern.compile(re).matcher(s).replaceFirst(with); }
    public static String[] regexSplit(String s, String re) { return probe.holo.java.util.regex.Pattern.compile(re).split(s, 0); }
    public static String[] regexSplit(String s, String re, int limit) { return probe.holo.java.util.regex.Pattern.compile(re).split(s, limit); }

    public static void yieldThread() {}

    public static java.util.Enumeration<java.net.URL> getResources(ClassLoader cl, String name) {
        java.net.URL u = getResource(cl, name);
        return u != null ? java.util.Collections.enumeration(java.util.Collections.singletonList(u)) : java.util.Collections.emptyEnumeration();
    }

    public static java.util.Enumeration<java.net.URL> getSystemResources(String name) {
        return getResources(Compat.class.getClassLoader(), name);
    }

    private static java.net.URL embeddedResourceUrl(ClassLoader cl, String path) {
        if (path == null) return null;
        String clean = path.startsWith("/") ? path.substring(1) : path;
        ClassLoader loader = cl != null ? cl : Compat.class.getClassLoader();
        if (loader == null) return null;
        try (java.io.InputStream in = loader.getResourceAsStream(clean)) {
            if (in == null) return null;
        } catch (java.io.IOException ignored) {
            return null;
        }
        try {
            return new java.net.URL("https://holo-resource.invalid/" + clean);
        } catch (java.net.MalformedURLException e) {
            return null;
        }
    }

    /** Embedded module assets (assets/...) get a synthetic URL read via UrlFetchKt; missing resources return null. */
    public static java.net.URL getResource(ClassLoader cl, String name) {
        return embeddedResourceUrl(cl, name);
    }

    public static java.net.URL getResource(Class<?> c, String name) {
        if (c == null || name == null) return null;
        String path = name;
        if (!name.startsWith("/")) {
            String cn = c.getName();
            int dot = cn.lastIndexOf('.');
            path = dot > 0 ? cn.substring(0, dot).replace('.', '/') + "/" + name : name;
        }
        return embeddedResourceUrl(c.getClassLoader(), path);
    }

    /** Thread.sleep: the host waits (the module has one thread). */
    public static void sleep(long ms) { Host.sleep(ms); }

    /**
     * Object.wait: the module has one thread, so nothing can ever wake a waiter. A wait with a time limit
     * runs out its time; a wait without one would never end, so it stops with a clear error instead.
     */
    public static void objectWait(Object o, long ms, int nanos) {
        if (ms < 0 || nanos < 0) throw new IllegalArgumentException("negative wait time");
        if (ms == 0 && nanos == 0) throw new IllegalStateException("waits forever, but a module has no other thread to wake it");
        Host.sleep(ms + (nanos > 0 ? 1 : 0));
    }
    public static void objectWait(Object o, long ms) { objectWait(o, ms, 0); }
    public static void objectWait(Object o) { objectWait(o, 0L, 0); }

    /** Dispatchers.IO and Dispatchers.Default: single-threaded immediate dispatcher that implements Delay. */
    public static kotlinx.coroutines.CoroutineDispatcher ioDispatcher() { return probe.ImmediateDispatcher.INSTANCE; }

    /** Dispatchers.Main: single-threaded immediate main dispatcher so Main.immediate works too. */
    public static kotlinx.coroutines.MainCoroutineDispatcher mainDispatcher() { return probe.ImmediateMainDispatcher.INSTANCE; }

    public static boolean charsetIsSupported(String name) {
        try {
            charsetForName(name);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static java.nio.charset.Charset charsetForName(String name) {
        try {
            return java.nio.charset.Charset.forName(name);
        } catch (RuntimeException e) {
            if (name != null) {
                String k = name.trim().toLowerCase(Locale.ROOT);
                if (k.equals("windows-1252") || k.equals("cp1252")) {
                    return java.nio.charset.StandardCharsets.ISO_8859_1;
                }
                if (k.equals("ms932") || k.equals("shift_jis") || k.equals("shift-jis") || k.equals("sjis")
                        || k.equals("windows-31j") || k.equals("cp932")
                        || k.equals("gbk") || k.equals("gb2312") || k.equals("gb18030")
                        || k.equals("big5") || k.equals("euc-jp") || k.equals("euc-kr") || k.equals("euc-cn")
                        || k.equals("windows-1251") || k.equals("cp1251")) {
                    return java.nio.charset.StandardCharsets.UTF_8;
                }
            }
            throw e;
        }
    }

    /** No network stack inside the module except the host's HTTP import. */
    public static java.net.URLConnection openConnection(java.net.URL url) throws java.io.IOException {
        throw new java.io.IOException("URL connections are not available in the module: " + url);
    }

    public static java.io.InputStream urlOpenStream(java.net.URL url) throws java.io.IOException { return probe.UrlFetchKt.fetchUrl(url); }

    /** Jsoup.connect: the page is asked of the module's network client (jsoup's own downloader needs Java networking). */
    public static org.jsoup.Connection jsoupConnect(String url) { return new probe.HostJsoupConnection(url); }

    public static int availableProcessors(Runtime r) { return 1; }

    public static java.lang.reflect.Type getGenericSuperclass(Class<?> c) { return null; }

    /** Method.isDefault: TeaVM's Method does not have it. Answers false (an ordinary method, not an interface default). */
    public static boolean methodIsDefault(java.lang.reflect.Method m) { return false; }

    /** ConcurrentHashMap.newKeySet: a plain set (one thread). */
    public static java.util.HashSet<Object> newKeySet() { return new java.util.HashSet<>(); }

    /** Thread.start for a module with one thread: the thread's work runs now, to its end. An exception ends it, as it ends a real thread. */
    public static void threadStart(Thread t) {
        try {
            t.run();
        } catch (Throwable e) {
            // a real thread would print this and end
        }
    }
    public static void threadJoin(Thread t) {}
    public static void threadJoin(Thread t, long ms) {}
    public static void threadInterrupt(Thread t) {}

    /** No security manager in a module: the security context is nothing and every permission check passes. */
    public static Object getSecurityContext(SecurityManager m) { return null; }
    public static Class<?>[] getClassContext(SecurityManager m) { return new Class<?>[0]; }
    public static void accessCheck(java.security.AccessControlContext c, java.security.Permission p) {}
    public static void varHandleFence() {}

    private static final StackTraceElement[] SYNTHETIC_STACK_TRACE = new StackTraceElement[] {
        new StackTraceElement("_COROUTINE._BOUNDARY", "_", "_", -1)
    };

    /** TeaVM JS returns an empty stack trace array when debug tables are omitted; provide a synthetic frame so
     *  callers like kotlinx.coroutines StackTraceRecoveryKt do not crash reading stackTrace[0].fileName. */
    public static StackTraceElement[] getStackTrace(Throwable t) {
        if (t == null) return SYNTHETIC_STACK_TRACE;
        StackTraceElement[] st = t.getStackTrace();
        return (st != null && st.length > 0) ? st : SYNTHETIC_STACK_TRACE;
    }

    // ---- Native HTML5 DOM, Jsoup, String case, and zero-copy ResponseBody accelerators

    public static org.jsoup.nodes.Document jsoupParse(String html) {
        return org.jsoup.nodes.NativeJsoup.parse(html);
    }

    public static org.jsoup.nodes.Document jsoupParse(String html, String baseUri) {
        return org.jsoup.nodes.NativeJsoup.parse(html, baseUri);
    }

    public static org.jsoup.nodes.Document jsoupParse(String html, org.jsoup.parser.Parser parser) {
        return org.jsoup.nodes.NativeJsoup.parse(html, parser);
    }

    public static org.jsoup.nodes.Document jsoupParse(String html, String baseUri, org.jsoup.parser.Parser parser) {
        return org.jsoup.nodes.NativeJsoup.parse(html, baseUri, parser);
    }

    public static org.jsoup.nodes.Document jsoupParse(java.io.InputStream in, String charsetName, String baseUri) throws java.io.IOException {
        return org.jsoup.nodes.NativeJsoup.parse(in, charsetName, baseUri);
    }

    public static org.jsoup.nodes.Document jsoupParse(java.io.InputStream in, String charsetName, String baseUri, org.jsoup.parser.Parser parser) throws java.io.IOException {
        return org.jsoup.nodes.NativeJsoup.parse(in, charsetName, baseUri, parser);
    }

    public static org.jsoup.nodes.Document jsoupParseBodyFragment(String bodyHtml) {
        return org.jsoup.nodes.NativeJsoup.parseBodyFragment(bodyHtml);
    }

    public static org.jsoup.nodes.Document jsoupParseBodyFragment(String bodyHtml, String baseUri) {
        return org.jsoup.nodes.NativeJsoup.parseBodyFragment(bodyHtml, baseUri);
    }

    public static String jsoupUnescapeEntities(String str, boolean inAttribute) {
        return org.jsoup.nodes.NativeJsoup.unescapeEntities(str, inAttribute);
    }

    public static org.jsoup.nodes.Element elementParent(org.jsoup.nodes.Element el) {
        if (el == null) return null;
        if (el instanceof org.jsoup.nodes.NativeElement) return ((org.jsoup.nodes.NativeElement) el).nativeParent();
        if (el instanceof org.jsoup.nodes.NativeDocument) return null;
        return el.parent();
    }

    public static org.jsoup.nodes.Node nodeParent(org.jsoup.nodes.Node n) {
        if (n == null) return null;
        if (n instanceof org.jsoup.nodes.NativeElement) return ((org.jsoup.nodes.NativeElement) n).nativeParent();
        if (n instanceof org.jsoup.nodes.NativeDocument) return null;
        return n.parent();
    }

    public static org.jsoup.nodes.Node nodeParentNode(org.jsoup.nodes.Node n) {
        if (n == null) return null;
        if (n instanceof org.jsoup.nodes.NativeElement) return ((org.jsoup.nodes.NativeElement) n).nativeParent();
        if (n instanceof org.jsoup.nodes.NativeDocument) return null;
        return n.parentNode();
    }

    public static org.jsoup.nodes.Element nodeParentElement(org.jsoup.nodes.Node n) {
        if (n == null) return null;
        if (n instanceof org.jsoup.nodes.NativeElement) return ((org.jsoup.nodes.NativeElement) n).nativeParent();
        if (n instanceof org.jsoup.nodes.NativeDocument) return null;
        return n.parentElement();
    }

    /** Fast zero-regex replacement for Jsoup StringUtil.stripControlChars (used on fallback/materialized docs). */
    public static String stripControlChars(String input) {
        if (input == null || input.isEmpty()) return input;
        int n = input.length();
        int first = -1;
        for (int i = 0; i < n; i++) {
            if (input.charAt(i) <= 0x1f) { first = i; break; }
        }
        if (first < 0) return input;
        StringBuilder sb = new StringBuilder(n);
        sb.append(input, 0, first);
        for (int i = first + 1; i < n; i++) {
            char c = input.charAt(i);
            if (c > 0x1f) sb.append(c);
        }
        return sb.toString();
    }

    private static final java.util.Map<String, org.jsoup.select.Evaluator> SELECTOR_CACHE =
            new java.util.LinkedHashMap<String, org.jsoup.select.Evaluator>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, org.jsoup.select.Evaluator> e) {
                    return size() > 128;
                }
            };

    public static org.jsoup.select.Evaluator queryParserParse(String query) {
        if (query == null) return org.jsoup.select.QueryParser.parse(null);
        org.jsoup.select.Evaluator cached = SELECTOR_CACHE.get(query);
        if (cached != null) return cached;
        org.jsoup.select.Evaluator ev = org.jsoup.select.QueryParser.parse(query);
        SELECTOR_CACHE.put(query, ev);
        return ev;
    }

    private static boolean isDefaultCaseLocale(Locale locale) {
        if (locale == null) return true;
        String lang = locale.getLanguage();
        return lang == null || lang.isEmpty() || lang.equals("en");
    }

    public static String stringToLowerCase(String s, Locale locale) {
        if (s == null) throw new NullPointerException();
        if (!HostNative.IS_JVM && isDefaultCaseLocale(locale)) {
            return HostNative.jsLowerCase(s);
        }
        return locale == null ? s.toLowerCase(Locale.ROOT) : s.toLowerCase(locale);
    }

    public static String stringToUpperCase(String s, Locale locale) {
        if (s == null) throw new NullPointerException();
        if (!HostNative.IS_JVM && isDefaultCaseLocale(locale)) {
            return HostNative.jsUpperCase(s);
        }
        return locale == null ? s.toUpperCase(Locale.ROOT) : s.toUpperCase(locale);
    }

    public static String responseBodyString(okhttp3.ResponseBody body) throws java.io.IOException {
        if (body instanceof okhttp3.FastByteResponseBody) {
            return ((okhttp3.FastByteResponseBody) body).fastString();
        }
        return body.string();
    }

    public static byte[] responseBodyBytes(okhttp3.ResponseBody body) throws java.io.IOException {
        if (body instanceof okhttp3.FastByteResponseBody) {
            return ((okhttp3.FastByteResponseBody) body).fastBytes();
        }
        return body.bytes();
    }

    public static java.io.InputStream responseBodyByteStream(okhttp3.ResponseBody body) {
        if (body instanceof okhttp3.FastByteResponseBody) {
            return ((okhttp3.FastByteResponseBody) body).fastByteStream();
        }
        return body.byteStream();
    }
}
