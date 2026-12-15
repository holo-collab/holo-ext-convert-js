@file:Suppress("unused")

package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Hoster.Companion.toHosterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Raised by the defaults an extension has not replaced. */
class NotOverridden(what: String) : UnsupportedOperationException(what)

/** The anime counterpart of HttpSource: the request/parse pairs an extension fills in, and the suspend calls the module
 *  makes on them. Where the library has two ways to give videos (an episode's list directly, or hosters), both are here:
 *  an extension that fills in `videoListParse(Response)` is asked through it, one that fills in `hosterListParse` or
 *  `getHosterList` through that. */
abstract class AnimeHttpSource : AnimeCatalogueSource {
    protected val network: NetworkHelper get() = NetworkHelper.instance

    abstract val baseUrl: String
    open val versionId: Int = 1

    override val id: Long by lazy { generateId(name, lang, versionId) }

    val headers: Headers by lazy { headersBuilder().build() }

    open val client: OkHttpClient get() = network.client

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder().apply {
        add("User-Agent", network.defaultUserAgentProvider())
    }

    override fun toString(): String = "$name (${lang.uppercase()})"

    override val supportsLatest: Boolean get() = true
    override fun getFilterList(): AnimeFilterList = AnimeFilterList()

    // ---- popular, latest, search
    override suspend fun getPopularAnime(page: Int): AnimesPage = client.newCall(popularAnimeRequest(page)).awaitSuccess().use { popularAnimeParse(it) }
    protected abstract fun popularAnimeRequest(page: Int): Request
    protected abstract fun popularAnimeParse(response: Response): AnimesPage

    override suspend fun getLatestUpdates(page: Int): AnimesPage = client.newCall(latestUpdatesRequest(page)).awaitSuccess().use { latestUpdatesParse(it) }
    protected abstract fun latestUpdatesRequest(page: Int): Request
    protected abstract fun latestUpdatesParse(response: Response): AnimesPage

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage =
        client.newCall(searchAnimeRequest(page, query, filters)).awaitSuccess().use { searchAnimeParse(it) }
    protected abstract fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request
    protected abstract fun searchAnimeParse(response: Response): AnimesPage

    // ---- details, episodes
    open fun getAnimeUrl(anime: SAnime): String = animeDetailsRequest(anime).url.toString()
    override suspend fun getAnimeDetails(anime: SAnime): SAnime =
        client.newCall(animeDetailsRequest(anime)).awaitSuccess().use { animeDetailsParse(it).apply { initialized = true } }
    open fun animeDetailsRequest(anime: SAnime): Request = GET(baseUrl + anime.url, headers)
    protected abstract fun animeDetailsParse(response: Response): SAnime

    open suspend fun getSeasonList(anime: SAnime): List<SAnime> =
        client.newCall(seasonListRequest(anime)).awaitSuccess().use { seasonListParse(it) }
    protected open fun seasonListRequest(anime: SAnime): Request = GET(baseUrl + anime.url, headers)
    protected open fun seasonListParse(response: Response): List<SAnime> = throw NotOverridden("seasonListParse")

    open fun getEpisodeUrl(episode: SEpisode): String = baseUrl + episode.url
    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> =
        client.newCall(episodeListRequest(anime)).awaitSuccess().use { episodeListParse(it) }
    protected open fun episodeListRequest(anime: SAnime): Request = GET(baseUrl + anime.url, headers)
    protected abstract fun episodeListParse(response: Response): List<SEpisode>

    // ---- videos, the old way: an episode's list straight away
    open suspend fun getVideoList(episode: SEpisode): List<Video> =
        client.newCall(videoListRequest(episode)).awaitSuccess().use { videoListParse(it) }
    protected open fun videoListRequest(episode: SEpisode): Request = GET(baseUrl + episode.url, headers)
    protected open fun videoListParse(response: Response): List<Video> = throw NotOverridden("videoListParse")

    // ---- videos, with hosters
    override suspend fun getHosterList(episode: SEpisode): List<Hoster> {
        val old = try { getVideoList(episode) } catch (e: NotOverridden) { null }
        if (old != null) return old.toHosterList()
        return client.newCall(hosterListRequest(episode)).awaitSuccess().use { hosterListParse(it) }
    }
    protected open fun hosterListRequest(episode: SEpisode): Request = GET(baseUrl + episode.url, headers)
    protected open fun hosterListParse(response: Response): List<Hoster> = throw NotOverridden("hosterListParse")

    override suspend fun getVideoList(hoster: Hoster): List<Video> =
        client.newCall(videoListRequest(hoster)).awaitSuccess().use { videoListParse(it, hoster) }
    protected open fun videoListRequest(hoster: Hoster): Request = GET(hoster.hosterUrl, headers)
    protected open fun videoListParse(response: Response, hoster: Hoster): List<Video> = throw NotOverridden("videoListParse(hoster)")

    // ---- a video whose address is not known yet
    open suspend fun resolveVideo(video: Video): Video? {
        if (video.videoUrl.isNotEmpty() || video.initialized) return video.copy(initialized = true)
        val url = client.newCall(videoUrlRequest(video)).awaitSuccess().use { videoUrlParse(it) }
        return video.copy(videoUrl = url, initialized = true)
    }
    open suspend fun getVideoUrl(video: Video): String = resolveVideo(video)?.videoUrl ?: ""
    protected open fun videoUrlRequest(video: Video): Request = GET(video.videoPageUrl, headers)
    protected open fun videoUrlParse(response: Response): String = throw NotOverridden("videoUrlParse")

    // ---- helpers extensions use
    fun SEpisode.setUrlWithoutDomain(url: String) { this.url = getUrlWithoutDomain(url) }
    fun SAnime.setUrlWithoutDomain(url: String) { this.url = getUrlWithoutDomain(url) }

    private fun getUrlWithoutDomain(orig: String): String = try {
        val uri = java.net.URI(orig.replace(" ", "%20"))
        var out = uri.path
        if (uri.query != null) out += "?" + uri.query
        if (uri.fragment != null) out += "#" + uri.fragment
        out
    } catch (_: java.net.URISyntaxException) {
        orig
    }

    open fun prepareNewEpisode(episode: SEpisode, anime: SAnime) {}

    companion object {
        /** The source id the app derives from name, language and version: the first 8 bytes of MD5("name/lang/version"). */
        fun generateId(name: String, lang: String, versionId: Int): Long {
            val key = "${name.lowercase()}/$lang/$versionId"
            val bytes = java.security.MessageDigest.getInstance("MD5").digest(key.toByteArray())
            return (0..7).map { bytes[it].toLong() and 0xff shl 8 * (7 - it) }.reduce(Long::or) and Long.MAX_VALUE
        }
    }
}

/** Selector-based version: an extension gives CSS selectors and a function per element. */
abstract class ParsedAnimeHttpSource : AnimeHttpSource() {
    override fun popularAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(popularAnimeSelector()).map { popularAnimeFromElement(it) }
        val hasNextPage = popularAnimeNextPageSelector()?.let { document.select(it).first() } != null
        return AnimesPage(animes, hasNextPage)
    }
    protected abstract fun popularAnimeSelector(): String
    protected abstract fun popularAnimeFromElement(element: Element): SAnime
    protected abstract fun popularAnimeNextPageSelector(): String?

    override fun searchAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(searchAnimeSelector()).map { searchAnimeFromElement(it) }
        val hasNextPage = searchAnimeNextPageSelector()?.let { document.select(it).first() } != null
        return AnimesPage(animes, hasNextPage)
    }
    protected abstract fun searchAnimeSelector(): String
    protected abstract fun searchAnimeFromElement(element: Element): SAnime
    protected abstract fun searchAnimeNextPageSelector(): String?

    override fun latestUpdatesParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
        val hasNextPage = latestUpdatesNextPageSelector()?.let { document.select(it).first() } != null
        return AnimesPage(animes, hasNextPage)
    }
    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SAnime
    protected abstract fun latestUpdatesNextPageSelector(): String?

    override fun animeDetailsParse(response: Response): SAnime = animeDetailsParse(response.asJsoup())
    protected abstract fun animeDetailsParse(document: Document): SAnime

    override fun episodeListParse(response: Response): List<SEpisode> = response.asJsoup().select(episodeListSelector()).map { episodeFromElement(it) }
    protected abstract fun episodeListSelector(): String
    protected abstract fun episodeFromElement(element: Element): SEpisode

    override fun videoListParse(response: Response): List<Video> = response.asJsoup().select(videoListSelector()).map { videoFromElement(it) }
    protected open fun videoListSelector(): String = throw NotOverridden("videoListSelector")
    protected open fun videoFromElement(element: Element): Video = throw NotOverridden("videoFromElement")

    override fun videoUrlParse(response: Response): String = videoUrlParse(response.asJsoup())
    protected open fun videoUrlParse(document: Document): String = throw NotOverridden("videoUrlParse(document)")
}
