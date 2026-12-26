@file:Suppress("unused")
@file:JvmName("JsoupExtensionsKt")

package eu.kanade.tachiyomi.util

import okhttp3.FastByteResponseBody
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.NativeJsoup

/** The page as a document; [html] replaces the body when the caller already has the text. */
fun Response.asJsoup(html: String? = null): Document {
    val url = request.url.toString()
    if (html != null) return NativeJsoup.parse(html, url)
    val b = body
    if (b is FastByteResponseBody) {
        val cs = b.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        if (cs == Charsets.UTF_8) {
            return NativeJsoup.parseBytes(b.rawBuf, b.rawOff, b.rawLen, url)
        }
        return NativeJsoup.parse(b.fastString(), url)
    }
    return NativeJsoup.parse(b.string(), url)
}

fun Element.selectText(css: String, defaultValue: String? = null): String? = selectFirst(css)?.text() ?: defaultValue

fun Element.selectInt(css: String, defaultValue: Int = 0): Int = selectFirst(css)?.text()?.toIntOrNull() ?: defaultValue

fun Element.attrOrText(css: String): String = if (css != "text") attr(css) else text()
