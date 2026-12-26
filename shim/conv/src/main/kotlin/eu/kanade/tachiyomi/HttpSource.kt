@file:Suppress("unused")

package eu.kanade.tachiyomi.source.online

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request

// Probe copy of HttpSource (lib 1.6): only the members a KeiSource-based extension touches.
abstract class HttpSource : CatalogueSource {
    protected val network: NetworkHelper get() = NetworkHelper.instance

    abstract val baseUrl: String
    open fun getHomeUrl(): String = baseUrl
    open val versionId: Int = 1

    override val id: Long get() = throw UnsupportedOperationException("id must be given by the extension")

    // Field name matters: KeiSource replaces `headers$delegate` by reflection.
    val headers: Headers by lazy { headersBuilder().build() }

    open val client: OkHttpClient get() = network.client

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder().apply {
        add("User-Agent", NetworkHelper.DEFAULT_USER_AGENT)
    }

    override fun toString(): String = "$name (${lang.uppercase()})"

    override suspend fun getPopularManga(page: Int): MangasPage = throw UnsupportedOperationException()
    override suspend fun getLatestUpdates(page: Int): MangasPage = throw UnsupportedOperationException()
    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage = throw UnsupportedOperationException()
    override suspend fun getMangaUpdate(manga: SManga, chapters: List<SChapter>, fetchDetails: Boolean, fetchChapters: Boolean): SMangaUpdate = throw UnsupportedOperationException()
    override suspend fun getPageList(chapter: SChapter): List<Page> = throw UnsupportedOperationException()
    open suspend fun getImageUrl(page: Page): String = throw UnsupportedOperationException()

    protected open fun imageRequest(page: Page): Request = Request.Builder().url(page.imageUrl!!).headers(headers).build()

    /** For the host: the request the extension makes for a page's picture. */
    fun holoImageRequest(page: Page): Request = imageRequest(page)

    fun SChapter.setUrlWithoutDomain(url: String) { this.url = getUrlWithoutDomain(url) }
    fun SManga.setUrlWithoutDomain(url: String) { this.url = getUrlWithoutDomain(url) }

    private fun getUrlWithoutDomain(orig: String): String {
        val scheme = orig.indexOf("://")
        if (scheme > 0 && orig.indexOf(' ') < 0) {
            val slash = orig.indexOf('/', scheme + 3)
            if (slash >= 0) return orig.substring(slash)
            val q = orig.indexOf('?', scheme + 3)
            if (q >= 0) return orig.substring(q)
            val f = orig.indexOf('#', scheme + 3)
            if (f >= 0) return orig.substring(f)
            return ""
        }
        return try {
            val uri = java.net.URI(orig.replace(" ", "%20"))
            var out = uri.path
            if (uri.query != null) out += "?" + uri.query
            if (uri.fragment != null) out += "#" + uri.fragment
            out
        } catch (_: java.net.URISyntaxException) {
            orig
        }
    }

    open fun getMangaUrl(manga: SManga): String = baseUrl + manga.url
    open fun getChapterUrl(chapter: SChapter): String = baseUrl + chapter.url
    open fun prepareNewChapter(chapter: SChapter, manga: SManga) {}
}
