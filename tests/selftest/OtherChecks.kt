package selftest

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl

@Serializable
data class Inner(@ProtoNumber(1) val id: Int, @ProtoNumber(2) val name: String)

@Serializable
data class Outer(
    @ProtoNumber(1) val a: Int,
    @ProtoNumber(2) val s: String,
    @ProtoNumber(3) val items: List<Inner> = emptyList(),
    @ProtoNumber(4) val maybe: Inner? = null,
    @ProtoNumber(5) val big: Long = 0,
)

fun otherChecks(c: Checks) {
    // ProtoBuf (the MANGA Plus answers are protobuf)
    c.check("ProtoBuf encode: the protobuf guide example (a=150)") {
        expect("bytes", "089601", hex(ProtoBuf.encodeToByteArray(Outer.serializer(), Outer(150, ""))).substring(0, 6))
    }
    c.check("ProtoBuf round trip with strings, a list, a nested message and a long") {
        val v = Outer(150, "testing", listOf(Inner(1, "one"), Inner(2, "two")), Inner(7, "seven"), 1L shl 40)
        val bytes = ProtoBuf.encodeToByteArray(Outer.serializer(), v)
        expect("bytes start", "0896011207" + hex("testing".toByteArray()), hex(bytes).substring(0, 24))
        val back = ProtoBuf.decodeFromByteArray(Outer.serializer(), bytes)
        if (back != v) throw AssertionError("got $back")
    }
    c.check("ProtoBuf decode of bytes written by another encoder") {
        // field 1 = 150, field 2 = "testing", field 5 = 2^40 (varint)
        val back = ProtoBuf.decodeFromByteArray(Outer.serializer(), unhex("08960112077465737469 6e67 28 8080808080 20".replace(" ", "")))
        expect("a", "150", back.a.toString()); expect("s", "testing", back.s); expect("big", (1L shl 40).toString(), back.big.toString())
    }
    // OkHttp public suffix list
    c.check("public suffix: topPrivateDomain of www.example.co.uk") {
        expect("domain", "example.co.uk", "https://www.example.co.uk/a".toHttpUrl().topPrivateDomain().toString())
    }
    c.check("public suffix: topPrivateDomain of a.b.example.com, and of a bare suffix") {
        expect("com", "example.com", "https://a.b.example.com/".toHttpUrl().topPrivateDomain().toString())
        expect("suffix", "null", "https://co.uk/".toHttpUrl().topPrivateDomain().toString())
    }
    c.check("public suffix: private-section entry (github.io)") {
        expect("github.io", "user.github.io", "https://x.user.github.io/".toHttpUrl().topPrivateDomain().toString())
    }
    c.check("cookie with a Domain attribute is accepted") {
        val ck = Cookie.parse("https://www.example.com/".toHttpUrl(), "sid=1; Domain=example.com; Path=/; Max-Age=60")
        if (ck == null || ck.domain != "example.com") throw AssertionError("cookie $ck")
        if (!ck.matches("https://img.example.com/x".toHttpUrl())) throw AssertionError("does not match a sub domain")
    }
    // OkHttp client settings that are accepted and kept
    c.check("OkHttpClient.Builder accepts dns, TLS settings, proxy and hostname verifier") {
        val tm = object : javax.net.ssl.X509TrustManager {
            override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
        }
        val ctx = javax.net.ssl.SSLContext.getInstance("TLS")
        ctx.init(null, arrayOf<javax.net.ssl.TrustManager>(tm), java.security.SecureRandom())
        val dns = object : okhttp3.Dns { override fun lookup(hostname: String): List<java.net.InetAddress> = throw java.net.UnknownHostException(hostname) }
        val client = okhttp3.OkHttpClient.Builder()
            .dns(dns)
            .sslSocketFactory(ctx.socketFactory, tm)
            .hostnameVerifier { _, _ -> true }
            .proxy(java.net.Proxy.NO_PROXY)
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
        if (client.dns() !== dns) throw AssertionError("dns not kept")
        if (client.x509TrustManager() !== tm) throw AssertionError("trust manager not kept")
        expect("protocols", "[http/1.1]", client.protocols().toString())
        expect("followSslRedirects", "false", client.followSslRedirects().toString())
        val copy = client.newBuilder().build()
        if (copy.dns() !== dns) throw AssertionError("newBuilder lost dns")
        if (okhttp3.OkHttpClient().sslSocketFactory() == null) throw AssertionError("no default socket factory")
    }
    // thread pools
    // On a real JVM a pool runs tasks on its own threads, so the order check only applies to the module.
    val inModule = System.getProperty("probe.jvm") == null
    c.check("ThreadPoolExecutor runs tasks at once on the caller's thread") {
        val log = StringBuffer()
        val pool = java.util.concurrent.ThreadPoolExecutor(2, 4, 10, java.util.concurrent.TimeUnit.SECONDS, java.util.concurrent.LinkedBlockingQueue(),
            java.util.concurrent.ThreadFactory { r -> Thread(r) })
        try {
            pool.execute { log.append("a") }
            val f = pool.submit(java.util.concurrent.Callable { log.append("b"); 42 })
            expect("future", "42", f.get().toString())
            log.append("c")
            if (inModule) expect("order", "abc", log.toString())
            if (!f.isDone) throw AssertionError("not done")
        } finally {
            pool.shutdown()
        }
        try { pool.execute { }; throw AssertionError("no rejection") } catch (e: java.util.concurrent.RejectedExecutionException) {}
    }
    c.check("Executors: a failing task is reported by Future.get") {
        val ex = java.util.concurrent.Executors.newFixedThreadPool(3)
        try {
            val f = ex.submit(java.util.concurrent.Callable<Int> { throw IllegalStateException("boom") })
            try { f.get(); throw AssertionError("no exception") } catch (e: java.util.concurrent.ExecutionException) { expect("cause", "boom", e.cause?.message ?: "") }
            expect("invokeAll", "[1, 2]", ex.invokeAll(listOf(java.util.concurrent.Callable { 1 }, java.util.concurrent.Callable { 2 })).map { it.get() }.toString())
        } finally {
            ex.shutdown()   // on a real JVM the pool's threads would keep the process alive
        }
    }
    c.check("Semaphore, CopyOnWriteArraySet, LinkedBlockingQueue") {
        val s = java.util.concurrent.Semaphore(2)
        s.acquire(); if (!s.tryAcquire()) throw AssertionError("second permit"); if (s.tryAcquire()) throw AssertionError("third permit"); s.release()
        expect("permits", "1", s.availablePermits().toString())
        val set = java.util.concurrent.CopyOnWriteArraySet<String>()
        set.add("a"); set.add("b"); set.add("a")
        expect("set", "[a, b]", set.toString())
        val q = java.util.concurrent.LinkedBlockingQueue<Int>(); q.put(1); q.offer(2)
        expect("queue", "1", q.take().toString())
    }
    // Android pieces
    c.check("Application.getApplicationInfo, Log, Toast") {
        val app = android.app.Application.instance
        if ((app.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) throw AssertionError("debuggable")
        android.util.Log.i("t", "m"); android.util.Log.i("t", "m", RuntimeException("x")); android.util.Log.w("t", RuntimeException("y"))
        android.widget.Toast.makeText(app, "hello", android.widget.Toast.LENGTH_SHORT).show()
        if (app.getSystemService("window") != null) throw AssertionError("system service")
    }
    c.check("Html.fromHtml gives plain text") {
        expect("text", "Hello & bye\nsecond line", android.text.Html.fromHtml("<p>Hello &amp; <b>bye</b><br>second line</p>", android.text.Html.FROM_HTML_MODE_LEGACY).toString())
        expect("entities", "a < b \"q\"", android.text.Html.fromHtml("a &lt; b &quot;q&quot;").toString())
    }
    c.check("TextUtils") {
        if (!android.text.TextUtils.isEmpty("") || android.text.TextUtils.isEmpty("x")) throw AssertionError("isEmpty")
        expect("join", "a,b,c", android.text.TextUtils.join(",", listOf("a", "b", "c")))
        if (!android.text.TextUtils.isDigitsOnly("123") || android.text.TextUtils.isDigitsOnly("12a")) throw AssertionError("isDigitsOnly")
        expect("htmlEncode", "&lt;a&gt; &amp;", android.text.TextUtils.htmlEncode("<a> &"))
    }
    c.check("CookieManager is backed by the network client's cookie jar") {
        val cm = android.webkit.CookieManager.getInstance()
        cm.setCookie("https://www.example.com/", "adult=1; Path=/")
        cm.setCookie("https://www.example.com/", "lang=en; Domain=example.com; Path=/")
        expect("cookie header", "adult=1; lang=en", cm.getCookie("https://www.example.com/x") ?: "null")
        val jar = eu.kanade.tachiyomi.network.NetworkHelper.instance.cookieJar.loadForRequest("https://img.example.com/".toHttpUrl())
        expect("seen by the client", "[lang=en]", jar.map { it.name + "=" + it.value }.toString())
        expect("other site", "null", cm.getCookie("https://other.test/") ?: "null")
        var removed: Boolean? = null
        cm.removeAllCookies { removed = it }
        expect("removed", "true", removed.toString())
        expect("after remove", "null", cm.getCookie("https://www.example.com/") ?: "null")
    }
    c.check("URLUtil and InvalidParameterException") {
        if (!android.webkit.URLUtil.isValidUrl("https://a.b/") || android.webkit.URLUtil.isValidUrl("a.b")) throw AssertionError("isValidUrl")
        try { throw java.security.InvalidParameterException("x") } catch (e: IllegalArgumentException) { expect("message", "x", e.message ?: "") }
    }
    c.check("Injekt hands out ProtoBuf and Json (the service table)") {
        val pb = uy.kohesive.injekt.Injekt.getInstance<ProtoBuf>(ProtoBuf::class.java)
        expect("protobuf", "089601", hex(pb.encodeToByteArray(Outer.serializer(), Outer(150, ""))).substring(0, 6))
        uy.kohesive.injekt.Injekt.getInstance<kotlinx.serialization.json.Json>(kotlinx.serialization.json.Json::class.java)
    }
    c.check("Dispatchers.Main and Main.immediate run without missing-module failure") {
        val out = probe.runSync {
            val a = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { "main" }
            val b = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { "imm" }
            "$a:$b"
        }
        expect("main", "main:imm", out)
    }
}
