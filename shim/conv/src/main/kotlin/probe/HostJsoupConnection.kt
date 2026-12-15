package probe

import eu.kanade.tachiyomi.network.NetworkHelper
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Connection
import org.jsoup.HttpStatusException
import org.jsoup.Jsoup
import org.jsoup.UnsupportedMimeTypeException
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser

/**
 * Jsoup.connect: jsoup's own downloader needs Java networking a module does not have. This one asks the module's
 * network client (its cookies, interceptors and the app's site checks included) and parses the answer with jsoup.
 * Fetching a page with get() or post() works; jsoup's separate request and response objects are not available.
 */
class HostJsoupConnection(private var url: String) : Connection {
    private var method = Connection.Method.GET
    private val headers = LinkedHashMap<String, String>()
    private val cookies = LinkedHashMap<String, String>()
    private val data = ArrayList<Pair<String, String>>()
    private var body: String? = null
    private var ignoreHttpErrors = false
    private var ignoreContentType = false
    private var parser: Parser? = null

    private fun unsupported(what: String): Nothing =
        throw UnsupportedOperationException("jsoup's $what is not available in a module")

    /** The request get() or post() sends; data goes in the address for GET and in a form body otherwise. */
    fun buildRequest(): Request {
        val b = Request.Builder()
        val hasBody = method != Connection.Method.GET && method != Connection.Method.HEAD
        if (!hasBody && data.isNotEmpty()) {
            val u = url.toHttpUrl().newBuilder()
            for ((k, v) in data) u.addQueryParameter(k, v)
            b.url(u.build())
        } else {
            b.url(url)
        }
        for ((k, v) in headers) b.header(k, v)
        if (cookies.isNotEmpty()) {
            val jar = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
            b.header("Cookie", headers["Cookie"]?.let { "$it; $jar" } ?: jar)
        }
        val reqBody = when {
            !hasBody -> null
            body != null -> body!!.toRequestBody(
                (headers["Content-Type"] ?: "application/x-www-form-urlencoded; charset=UTF-8").toMediaTypeOrNull())
            else -> FormBody.Builder().apply { for ((k, v) in data) add(k, v) }.build()
        }
        b.method(method.name, reqBody)
        return b.build()
    }

    private fun fetch(): Document {
        NetworkHelper.instance.client.newCall(buildRequest()).execute().use { resp ->
            if (!resp.isSuccessful && !ignoreHttpErrors) throw HttpStatusException("HTTP error fetching URL", resp.code, url)
            val type = resp.header("Content-Type")
            val textual = type == null || type.startsWith("text/") || type.contains("xml") || type.contains("html")
            if (!ignoreContentType && !textual) throw UnsupportedMimeTypeException("Unhandled content type", type, url)
            val text = resp.body?.string() ?: ""
            val p = parser ?: if (type != null && type.contains("xml") && !type.contains("html")) Parser.xmlParser() else Parser.htmlParser()
            return Jsoup.parse(text, resp.request.url.toString(), p)
        }
    }

    override fun get(): Document { method = Connection.Method.GET; return fetch() }
    override fun post(): Document { method = Connection.Method.POST; return fetch() }

    override fun newRequest(): Connection = HostJsoupConnection(url).also {
        it.headers.putAll(headers); it.cookies.putAll(cookies); it.ignoreHttpErrors = ignoreHttpErrors
        it.ignoreContentType = ignoreContentType; it.parser = parser
    }
    override fun url(url: java.net.URL): Connection { this.url = url.toString(); return this }
    override fun url(url: String): Connection { this.url = url; return this }
    override fun userAgent(userAgent: String): Connection = header("User-Agent", userAgent)
    override fun referrer(referrer: String): Connection = header("Referer", referrer)
    override fun header(name: String, value: String): Connection { headers[name] = value; return this }
    override fun headers(headers: Map<String, String>): Connection { this.headers.putAll(headers); return this }
    override fun cookie(name: String, value: String): Connection { cookies[name] = value; return this }
    override fun cookies(cookies: Map<String, String>): Connection { this.cookies.putAll(cookies); return this }
    override fun method(method: Connection.Method): Connection { this.method = method; return this }
    override fun ignoreHttpErrors(ignoreHttpErrors: Boolean): Connection { this.ignoreHttpErrors = ignoreHttpErrors; return this }
    override fun ignoreContentType(ignoreContentType: Boolean): Connection { this.ignoreContentType = ignoreContentType; return this }
    override fun parser(parser: Parser): Connection { this.parser = parser; return this }
    override fun requestBody(body: String): Connection { this.body = body; return this }
    override fun data(key: String, value: String): Connection { data.add(key to value); return this }
    override fun data(data: Map<String, String>): Connection { for ((k, v) in data) this.data.add(k to v); return this }
    override fun data(vararg keyvals: String): Connection {
        require(keyvals.size % 2 == 0) { "data needs key and value pairs" }
        for (i in keyvals.indices step 2) data.add(keyvals[i] to keyvals[i + 1])
        return this
    }
    override fun data(data: Collection<Connection.KeyVal>): Connection {
        for (kv in data) {
            if (kv.hasInputStream()) unsupported("file upload")
            this.data.add(kv.key() to kv.value())
        }
        return this
    }

    // The module's client decides these: it follows redirects, and the app sets time limits and secure connections.
    override fun timeout(millis: Int): Connection = this
    override fun maxBodySize(bytes: Int): Connection = this
    override fun postDataCharset(charset: String): Connection = this
    override fun sslSocketFactory(sslSocketFactory: javax.net.ssl.SSLSocketFactory): Connection = this
    override fun followRedirects(followRedirects: Boolean): Connection {
        if (!followRedirects) unsupported("followRedirects(false)")
        return this
    }

    override fun proxy(proxy: java.net.Proxy?): Connection = unsupported("proxy")
    override fun proxy(host: String, port: Int): Connection = unsupported("proxy")
    override fun data(key: String, filename: String, inputStream: java.io.InputStream): Connection = unsupported("file upload")
    override fun data(key: String, filename: String, inputStream: java.io.InputStream, contentType: String): Connection = unsupported("file upload")
    override fun data(key: String): Connection.KeyVal = unsupported("data(key)")
    override fun cookieStore(cookieStore: java.net.CookieStore): Connection = unsupported("cookieStore")
    override fun cookieStore(): java.net.CookieStore = unsupported("cookieStore")
    override fun execute(): Connection.Response = unsupported("execute (use get or post)")
    override fun request(): Connection.Request = unsupported("request()")
    override fun request(request: Connection.Request): Connection = unsupported("request()")
    override fun response(): Connection.Response = unsupported("response()")
    override fun response(response: Connection.Response): Connection = unsupported("response()")
}
