@file:Suppress("unused", "FunctionName")

package okhttp3

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import probe.Host
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

/**
 * Probe shim: same binary surface as OkHttp 5's client for what extensions call, but the
 * network step is one call to the host (Host.http). Everything else of OkHttp is real.
 */
open class OkHttpClient internal constructor(builder: Builder) : Call.Factory {
    private val interceptors: List<Interceptor> = builder.interceptors.toList()
    private val networkInterceptors: List<Interceptor> = builder.networkInterceptors.toList()
    private val followRedirects = builder.followRedirects
    private val cookieJar: CookieJar = builder.cookieJar
    private val dispatcher: Dispatcher = builder.dispatcher
    private val dns: Dns = builder.dns
    private val proxy: java.net.Proxy? = builder.proxy
    private val proxySelector: java.net.ProxySelector? = builder.proxySelector
    private val authenticator: Authenticator = builder.authenticator
    private val followSslRedirects: Boolean = builder.followSslRedirects
    private val retryOnConnectionFailure: Boolean = builder.retryOnConnectionFailure
    private val cache: Cache? = builder.cache
    private val sslSocketFactoryOrNull: javax.net.ssl.SSLSocketFactory? = builder.sslSocketFactory
    private val x509TrustManagerOrNull: javax.net.ssl.X509TrustManager? = builder.x509TrustManager
    private val hostnameVerifier: javax.net.ssl.HostnameVerifier = builder.hostnameVerifier
    private val certificatePinner: CertificatePinner = builder.certificatePinner
    private val protocols: List<Protocol> = builder.protocols

    constructor() : this(Builder())

    fun interceptors(): List<Interceptor> = interceptors
    fun networkInterceptors(): List<Interceptor> = networkInterceptors
    fun followRedirects(): Boolean = followRedirects
    fun cookieJar(): CookieJar = cookieJar
    fun dispatcher(): Dispatcher = dispatcher

    // Network settings that only matter to a client that opens connections itself. The module does not:
    // the app does the connecting, the TLS and the name lookup. These are kept so extensions can set and read them.
    fun dns(): Dns = dns
    fun proxy(): java.net.Proxy? = proxy
    fun proxySelector(): java.net.ProxySelector? = proxySelector
    fun authenticator(): Authenticator = authenticator
    fun followSslRedirects(): Boolean = followSslRedirects
    fun retryOnConnectionFailure(): Boolean = retryOnConnectionFailure
    fun cache(): Cache? = cache
    fun protocols(): List<Protocol> = protocols
    fun sslSocketFactory(): javax.net.ssl.SSLSocketFactory = sslSocketFactoryOrNull ?: javax.net.ssl.SSLContext.getDefault().socketFactory
    fun x509TrustManager(): javax.net.ssl.X509TrustManager? = x509TrustManagerOrNull ?: TrustedByTheApp
    fun hostnameVerifier(): javax.net.ssl.HostnameVerifier = hostnameVerifier
    fun certificatePinner(): CertificatePinner = certificatePinner
    fun connectTimeoutMillis(): Int = 10_000
    fun readTimeoutMillis(): Int = 10_000
    fun writeTimeoutMillis(): Int = 10_000
    fun callTimeoutMillis(): Int = 0

    override fun newCall(request: Request): Call = ProbeCall(this, request)
    open fun newWebSocket(request: Request, listener: WebSocketListener): WebSocket = throw IOException("WebSocket is not available in a module")

    open fun newBuilder(): Builder = Builder(this)

    class Builder() {
        internal val interceptors: MutableList<Interceptor> = mutableListOf()
        internal val networkInterceptors: MutableList<Interceptor> = mutableListOf()
        internal var followRedirects = true
        internal var cookieJar: CookieJar = CookieJar.NO_COOKIES
        internal var dispatcher: Dispatcher = Dispatcher()
        internal var dns: Dns = Dns.SYSTEM
        internal var proxy: java.net.Proxy? = null
        internal var proxySelector: java.net.ProxySelector? = null
        internal var authenticator: Authenticator = Authenticator.NONE
        internal var followSslRedirects = true
        internal var retryOnConnectionFailure = true
        internal var cache: Cache? = null
        internal var sslSocketFactory: javax.net.ssl.SSLSocketFactory? = null
        internal var x509TrustManager: javax.net.ssl.X509TrustManager? = null
        internal var hostnameVerifier: javax.net.ssl.HostnameVerifier = AcceptedByTheApp
        internal var certificatePinner: CertificatePinner = CertificatePinner.DEFAULT
        internal var protocols: List<Protocol> = listOf(Protocol.HTTP_2, Protocol.HTTP_1_1)

        constructor(client: OkHttpClient) : this() {
            interceptors += client.interceptors()
            networkInterceptors += client.networkInterceptors()
            followRedirects = client.followRedirects()
            cookieJar = client.cookieJar()
            dispatcher = client.dispatcher()
            dns = client.dns()
            proxy = client.proxy()
            proxySelector = client.proxySelector()
            authenticator = client.authenticator()
            followSslRedirects = client.followSslRedirects()
            retryOnConnectionFailure = client.retryOnConnectionFailure()
            cache = client.cache()
            hostnameVerifier = client.hostnameVerifier()
            certificatePinner = client.certificatePinner()
            protocols = client.protocols()
        }

        fun interceptors(): MutableList<Interceptor> = interceptors
        fun networkInterceptors(): MutableList<Interceptor> = networkInterceptors
        fun addInterceptor(interceptor: Interceptor) = apply { interceptors += interceptor }
        fun addNetworkInterceptor(interceptor: Interceptor) = apply { networkInterceptors += interceptor }
        fun dispatcher(d: Dispatcher) = apply { dispatcher = d }
        fun followRedirects(f: Boolean) = apply { followRedirects = f }
        fun followSslRedirects(f: Boolean) = apply { followSslRedirects = f }
        fun cookieJar(j: CookieJar) = apply { cookieJar = j }
        fun cache(c: Cache?) = apply { cache = c }
        fun callTimeout(t: Long, u: TimeUnit) = apply { }
        fun connectTimeout(t: Long, u: TimeUnit) = apply { }
        fun readTimeout(t: Long, u: TimeUnit) = apply { }
        fun writeTimeout(t: Long, u: TimeUnit) = apply { }
        fun retryOnConnectionFailure(b: Boolean) = apply { retryOnConnectionFailure = b }
        fun connectTimeout(d: kotlin.time.Duration) = apply { }
        fun readTimeout(d: kotlin.time.Duration) = apply { }
        fun writeTimeout(d: kotlin.time.Duration) = apply { }
        fun callTimeout(d: kotlin.time.Duration) = apply { }
        fun pingInterval(d: kotlin.time.Duration) = apply { }
        fun pingInterval(t: Long, u: TimeUnit) = apply { }
        fun authenticator(a: Authenticator) = apply { authenticator = a }
        fun proxyAuthenticator(a: Authenticator) = apply { }
        // Kept, not used: the app resolves names, connects and does the TLS (see TrustedByTheApp).
        fun dns(d: Dns) = apply { dns = d }
        /** Kept for the extensions that size a pool: the app makes the connections, so it has no effect. */
        fun connectionPool(p: ConnectionPool) = apply { }
        fun proxy(p: java.net.Proxy?) = apply { proxy = p }
        fun proxySelector(p: java.net.ProxySelector) = apply { proxySelector = p }
        fun socketFactory(f: javax.net.SocketFactory) = apply { }
        fun sslSocketFactory(f: javax.net.ssl.SSLSocketFactory, tm: javax.net.ssl.X509TrustManager) = apply { sslSocketFactory = f; x509TrustManager = tm }
        fun hostnameVerifier(v: javax.net.ssl.HostnameVerifier) = apply { hostnameVerifier = v }
        fun certificatePinner(p: CertificatePinner) = apply { certificatePinner = p }
        fun protocols(p: List<Protocol>) = apply { protocols = p.toList() }
        fun eventListener(l: EventListener) = apply { }
        fun eventListenerFactory(f: EventListener.Factory) = apply { }
        fun build(): OkHttpClient = OkHttpClient(this)
    }

    companion object
}

/** The trust manager the app uses for every connection: the module has none of its own. Checks nothing here. */
internal object TrustedByTheApp : javax.net.ssl.X509TrustManager {
    override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
    override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
    override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
}

/** Host name check of the module's client: not used, the app checks host names when it connects. */
internal object AcceptedByTheApp : javax.net.ssl.HostnameVerifier {
    override fun verify(hostname: String, session: javax.net.ssl.SSLSession): Boolean = true
}

class Dispatcher() {
    var maxRequests: Int = 64
    var maxRequestsPerHost: Int = 5
    fun cancelAll() {}
}

/** One request through the app interceptors, then the host. Runs on the caller's thread. */
internal class ProbeCall(private val client: OkHttpClient, private val originalRequest: Request) : Call {
    private var executed = false
    private var canceled = false

    override fun request(): Request = originalRequest

    override fun execute(): Response {
        executed = true
        val chain = ProbeChain(
            this,
            client,
            client.interceptors() + RedirectInterceptor(client) + client.networkInterceptors() + HostInterceptor(client),
            0,
            originalRequest,
        )
        return chain.proceed(originalRequest)
    }

    override fun enqueue(responseCallback: Callback) {
        // Synchronous: the host call blocks, so the callback runs before enqueue returns.
        val response = try {
            execute()
        } catch (e: IOException) {
            responseCallback.onFailure(this, e)
            return
        }
        responseCallback.onResponse(this, response)
    }

    override fun cancel() { canceled = true }
    override fun isExecuted() = executed
    override fun isCanceled() = canceled
    override fun timeout(): Timeout = Timeout.NONE
    override fun addEventListener(eventListener: EventListener) {}
    override fun <T : Any> tag(type: KClass<T>): T? = null
    override fun <T> tag(type: Class<out T>): T? = null
    override fun <T : Any> tag(type: KClass<T>, computeIfAbsent: () -> T): T = computeIfAbsent()
    override fun <T : Any> tag(type: Class<T>, computeIfAbsent: () -> T): T = computeIfAbsent()
    override fun clone(): Call = ProbeCall(client, originalRequest)
}

/** Follows redirects outside networkInterceptors (so networkInterceptors run per-hop and see the final request URL). */
internal class RedirectInterceptor(private val client: OkHttpClient) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var redirects = 0
        while (true) {
            val response = chain.proceed(request)
            val code = response.code
            val location = response.header("Location")
            val shouldFollow = client.followRedirects() && code in setOf(301, 302, 303, 307, 308) && location != null && redirects < 10
            if (!shouldFollow) return response
            val next = request.url.resolve(location!!) ?: return response
            if (!client.followSslRedirects() && next.scheme != request.url.scheme) return response
            response.close()
            val b = request.newBuilder().url(next)
            if (code == 303 || ((code == 301 || code == 302) && request.method == "POST")) b.method("GET", null)
            request = b.build()
            redirects++
        }
    }
}

/** The last step: execute one hop via the host and build an OkHttp Response. */
internal class HostInterceptor(private val client: OkHttpClient) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        val cookies = client.cookieJar().loadForRequest(request.url)
        if (cookies.isNotEmpty() && request.header("Cookie") == null) {
            request = request.newBuilder().header("Cookie", cookies.joinToString("; ") { "${it.name}=${it.value}" }).build()
        }
        val bodyBytes = request.body?.let { b -> okio.Buffer().also { b.writeTo(it) }.readByteArray() }
        val contentType = request.body?.contentType()?.toString()
        val raw = Host.http(request.method, request.url.toString(), request.headers.toMultimapFlat(contentType), bodyBytes)
            ?: throw IOException("host: network error for ${request.url}")
        val headers = Headers.Builder().apply { for ((k, v) in raw.headers) addUnsafeNonAscii(k, v) }.build()
        val cookiesSet = Cookie.parseAll(request.url, headers)
        if (cookiesSet.isNotEmpty()) client.cookieJar().saveFromResponse(request.url, cookiesSet)
        val mediaType = headers["Content-Type"]?.toMediaTypeOrNull()
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(raw.status)
            .message(raw.reason)
            .headers(headers)
            .body(FastByteResponseBody(raw.rawBuf, raw.bodyOffset, raw.bodyLen, mediaType))
            .sentRequestAtMillis(raw.sentAt)
            .receivedResponseAtMillis(raw.receivedAt)
            .build()
    }

    private fun Headers.toMultimapFlat(contentType: String?): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until size) out += name(i) to value(i)
        if (contentType != null && this["Content-Type"] == null) out += "Content-Type" to contentType
        return out
    }
}

/** Zero-copy ResponseBody backed directly by the raw buffer slice returned from `Host.http`. */
class FastByteResponseBody(
    @JvmField val rawBuf: ByteArray,
    @JvmField val rawOff: Int,
    @JvmField val rawLen: Int,
    private val mediaType: MediaType?,
) : ResponseBody() {
    override fun contentType(): MediaType? = mediaType
    override fun contentLength(): Long = rawLen.toLong()
    override fun source(): okio.BufferedSource = okio.Buffer().write(rawBuf, rawOff, rawLen)
    override fun close() {}

    fun fastByteStream(): java.io.InputStream = probe.FastByteInputStream(rawBuf, rawOff, rawLen)

    fun fastBytes(): ByteArray =
        if (rawOff == 0 && rawLen == rawBuf.size) rawBuf else rawBuf.copyOfRange(rawOff, rawOff + rawLen)

    fun fastString(): String {
        val cs = mediaType?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        if (cs == Charsets.UTF_8) {
            var off = rawOff
            var len = rawLen
            // Strip UTF-8 BOM to match OkHttp's ResponseBody.string() behavior.
            if (len >= 3 && rawBuf[off] == 0xEF.toByte() && rawBuf[off + 1] == 0xBB.toByte() && rawBuf[off + 2] == 0xBF.toByte()) {
                off += 3
                len -= 3
            }
            return Host.utf8(rawBuf, off, len)
        }
        return String(rawBuf, rawOff, rawLen, cs)
    }
}


internal class ProbeChain(
    private val call: Call,
    private val client: OkHttpClient,
    private val interceptors: List<Interceptor>,
    private val index: Int,
    private val request: Request,
) : Interceptor.Chain {
    override fun request() = request
    override fun proceed(request: Request): Response {
        check(index < interceptors.size)
        val next = ProbeChain(call, client, interceptors, index + 1, request)
        return interceptors[index].intercept(next)
    }
    override fun connection(): Connection? = null
    override fun call(): Call = call
    override fun connectTimeoutMillis() = 10_000
    override fun withConnectTimeout(timeout: Int, unit: TimeUnit) = this
    override fun readTimeoutMillis() = 10_000
    override fun withReadTimeout(timeout: Int, unit: TimeUnit) = this
    override fun writeTimeoutMillis() = 10_000
    override fun withWriteTimeout(timeout: Int, unit: TimeUnit) = this
    override val followSslRedirects get() = true
    override val followRedirects get() = client.followRedirects()
    override val dns: Dns get() = throw UnsupportedOperationException()
    override fun withDns(dns: Dns) = this
    override val socketFactory: javax.net.SocketFactory get() = throw UnsupportedOperationException()
    override fun withSocketFactory(socketFactory: javax.net.SocketFactory) = this
    override val retryOnConnectionFailure get() = false
    override fun withRetryOnConnectionFailure(retryOnConnectionFailure: Boolean) = this
    override val authenticator: Authenticator get() = Authenticator.NONE
    override fun withAuthenticator(authenticator: Authenticator) = this
    override val cookieJar: CookieJar get() = client.cookieJar()
    override fun withCookieJar(cookieJar: CookieJar) = this
    override val cache: Cache? get() = null
    override fun withCache(cache: Cache?) = this
    override val proxy: java.net.Proxy? get() = null
    override fun withProxy(proxy: java.net.Proxy?) = this
    override val proxySelector: java.net.ProxySelector get() = throw UnsupportedOperationException()
    override fun withProxySelector(proxySelector: java.net.ProxySelector) = this
    override val proxyAuthenticator: Authenticator get() = Authenticator.NONE
    override fun withProxyAuthenticator(proxyAuthenticator: Authenticator) = this
    override val sslSocketFactoryOrNull: javax.net.ssl.SSLSocketFactory? get() = null
    override fun withSslSocketFactory(sslSocketFactory: javax.net.ssl.SSLSocketFactory?, x509TrustManager: javax.net.ssl.X509TrustManager?) = this
    override val x509TrustManagerOrNull: javax.net.ssl.X509TrustManager? get() = null
    override val hostnameVerifier: javax.net.ssl.HostnameVerifier get() = throw UnsupportedOperationException()
    override fun withHostnameVerifier(hostnameVerifier: javax.net.ssl.HostnameVerifier) = this
    override val certificatePinner: CertificatePinner get() = CertificatePinner.DEFAULT
    override fun withCertificatePinner(certificatePinner: CertificatePinner) = this
    override val connectionPool: ConnectionPool get() = throw UnsupportedOperationException()
    override fun withConnectionPool(connectionPool: ConnectionPool) = this
    override val eventListener: EventListener get() = EventListener.NONE
}

internal class DryRunResult(val request: Request, val needsIntercept: Boolean)

private val SENTINEL_PNG = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
    0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
    0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
    0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
    0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
    0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00,
    0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(),
    0x42, 0x60, 0x82.toByte(),
)

private class SentinelResponseBody(private val mime: MediaType?) : ResponseBody() {
    var touched = false
    override fun contentType(): MediaType? = mime
    override fun contentLength(): Long = SENTINEL_PNG.size.toLong()
    override fun source(): okio.BufferedSource {
        touched = true
        return okio.Buffer().write(SENTINEL_PNG)
    }
}

/**
 * Runs custom interceptors with zero network I/O against a synthetic image response.
 * If no interceptor touches/replaces the response body, performs extra HTTP/img calls, or fails,
 * returns the interceptor-enriched Request with `needsIntercept = false` so the host can download
 * pages and covers in parallel over native HTTP/2.
 */
internal fun dryRunImageInterceptors(
    client: OkHttpClient,
    originalRequest: Request,
    customApp: List<Interceptor>,
    customNet: List<Interceptor>,
): DryRunResult {
    if (customApp.isEmpty() && customNet.isEmpty()) {
        return DryRunResult(originalRequest, false)
    }
    if (originalRequest.url.fragment != null) {
        return DryRunResult(originalRequest, true)
    }
    val lowPath = originalRequest.url.encodedPath.lowercase()
    val mimeStr = when {
        lowPath.endsWith(".jpg") || lowPath.endsWith(".jpeg") -> "image/jpeg"
        lowPath.endsWith(".webp") -> "image/webp"
        lowPath.endsWith(".avif") -> "image/avif"
        else -> "image/png"
    }
    val sentinel = SentinelResponseBody(mimeStr.toMediaTypeOrNull())
    var captured: Request = originalRequest
    var reachedTerminal = false
    val terminal = object : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            reachedTerminal = true
            captured = chain.request()
            return Response.Builder()
                .request(captured)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", mimeStr)
                .header("Content-Length", SENTINEL_PNG.size.toString())
                .body(sentinel)
                .build()
        }
    }
    val prev = Host.dryRunIntercept
    Host.dryRunIntercept = true
    return try {
        val chain = ProbeChain(
            ProbeCall(client, originalRequest),
            client,
            customApp + customNet + terminal,
            0,
            originalRequest,
        )
        val resp = chain.proceed(originalRequest)
        val passThrough = reachedTerminal
            && !sentinel.touched
            && resp.body === sentinel
            && resp.code == 200
            && captured.url == originalRequest.url
        if (passThrough) DryRunResult(captured, false) else DryRunResult(originalRequest, true)
    } catch (_: Throwable) {
        DryRunResult(originalRequest, true)
    } finally {
        Host.dryRunIntercept = prev
    }
}
