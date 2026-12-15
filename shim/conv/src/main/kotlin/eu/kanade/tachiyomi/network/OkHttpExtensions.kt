@file:Suppress("unused")
@file:JvmName("OkHttpExtensionsKt")

package eu.kanade.tachiyomi.network

import okhttp3.Call
import okhttp3.Response

/** The module has one thread and the host's HTTP call blocks, so "awaiting" is just running the call. */
suspend fun Call.await(): Response = execute()

suspend fun Call.awaitSuccess(): Response {
    val response = execute()
    if (!response.isSuccessful) {
        response.close()
        throw HttpException(response.code)
    }
    return response
}
