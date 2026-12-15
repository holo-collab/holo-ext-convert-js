@file:Suppress("unused")

package eu.kanade.tachiyomi.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class NetworkHelper {
    val cookieJar = MemoryCookieJar()
    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor(eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor())
        .addInterceptor(eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor { DEFAULT_USER_AGENT })
        .addInterceptor(eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor())
        .build()
    val cloudflareClient: OkHttpClient get() = client
    fun defaultUserAgentProvider(): String = DEFAULT_USER_AGENT

    companion object {
        const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Mobile Safari/537.36"
        @JvmStatic
        val instance: NetworkHelper by lazy { NetworkHelper() }
    }
}

class MemoryCookieJar : CookieJar {
    private val store = LinkedHashMap<String, Cookie>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (c in cookies) store["${c.domain}|${c.path}|${c.name}"] = c
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = probe.Host.nowMillis()
        return store.values.filter { it.expiresAt > now && it.matches(url) }
    }
    fun loadAll(): List<Cookie> = store.values.filter { it.expiresAt > probe.Host.nowMillis() }
    fun clear() { store.clear() }
}

class HttpException(val code: Int) : IllegalStateException("HTTP error $code")
