package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

// The app's default interceptors that keiyoushi's KeiSource checks for by simple name.

class UncaughtExceptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = try {
        chain.proceed(chain.request())
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException(e)
    }
}

class UserAgentInterceptor(private val ua: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val r = chain.request()
        return if (r.header("User-Agent").isNullOrEmpty()) chain.proceed(r.newBuilder().header("User-Agent", ua()).build()) else chain.proceed(r)
    }
}

/** No WebView here: a Cloudflare challenge is reported, not solved. */
class CloudflareInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if ((response.code == 403 || response.code == 503) && response.header("Server")?.startsWith("cloudflare") == true &&
            response.header("cf-mitigated") != null) {
            response.close()
            throw IOException("Cloudflare challenge: needs a WebView, not available in the module")
        }
        return response
    }
}
