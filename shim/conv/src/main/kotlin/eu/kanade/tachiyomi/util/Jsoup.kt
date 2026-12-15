@file:Suppress("unused")
@file:JvmName("JsoupExtensionsKt")

package eu.kanade.tachiyomi.util

import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The page as a document; [html] replaces the body when the caller already has the text. */
fun Response.asJsoup(html: String? = null): Document = Jsoup.parse(html ?: body.string(), request.url.toString())

fun Element.selectText(css: String, defaultValue: String? = null): String? = selectFirst(css)?.text() ?: defaultValue

fun Element.selectInt(css: String, defaultValue: Int = 0): Int = selectFirst(css)?.text()?.toIntOrNull() ?: defaultValue

fun Element.attrOrText(css: String): String = if (css != "text") attr(css) else text()
