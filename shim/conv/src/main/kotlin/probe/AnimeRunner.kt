@file:OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)

package probe

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Headers

/** The commands of an anime module (the app reads the formats described in holoconv/contract.py). */
object AnimeRunner {
    private val sources: List<AnimeSource> by lazy {
        when (val entry: Any = probe.EntryClass.create()) {
            is AnimeSourceFactory -> entry.createSources()
            is AnimeSource -> listOf(entry)
            else -> error("unknown entry class")
        }
    }

    private fun source(lang: String): AnimeSource = sources.firstOrNull { it.lang == lang } ?: error("no source for lang $lang")

    private fun esc(s: String?): String = s?.replace("\\", "\\\\")?.replace("\t", "\\t")?.replace("\n", "\\n") ?: ""

    private fun animeWithUrl(url: String, title: String = "") = SAnime.create().apply { this.url = url; this.title = title }

    private fun urlAndTitle(arg: String): Pair<String, String> {
        val f = arg.split('\t', limit = 2)
        return f[0] to f.getOrElse(1) { "" }
    }

    // ---- filters (the same JSON as for manga)
    private fun filtersToJson(list: List<AnimeFilter<*>>): JsonArray = buildJsonArray { for (f in list) add(filterToJson(f)) }

    private fun filterToJson(f: AnimeFilter<*>): JsonObject = buildJsonObject {
        when (f) {
            is AnimeFilter.Separator -> put("type", "separator")
            is AnimeFilter.Header -> { put("type", "header"); put("name", f.name) }
            is AnimeFilter.Text -> { put("type", "text"); put("name", f.name); put("state", f.state) }
            is AnimeFilter.CheckBox -> { put("type", "checkbox"); put("name", f.name); put("state", f.state) }
            is AnimeFilter.TriState -> { put("type", "tristate"); put("name", f.name); put("state", f.state) }
            is AnimeFilter.Select<*> -> {
                put("type", "select"); put("name", f.name)
                putJsonArray("values") { for (v in f.values) add(JsonPrimitive(v.toString())) }
                put("state", f.state)
            }
            is AnimeFilter.Sort -> {
                put("type", "sort"); put("name", f.name)
                putJsonArray("values") { for (v in f.values) add(JsonPrimitive(v)) }
                val sel = f.state
                put("index", if (sel == null) JsonNull else JsonPrimitive(sel.index))
                put("ascending", sel?.ascending ?: false)
            }
            is AnimeFilter.Group<*> -> {
                put("type", "group"); put("name", f.name)
                put("filters", filtersToJson(f.state.filterIsInstance<AnimeFilter<*>>()))
            }
        }
    }

    private fun applyFilters(list: List<AnimeFilter<*>>, arr: JsonArray) {
        for ((i, f) in list.withIndex()) {
            val j = arr.getOrNull(i) as? JsonObject ?: continue
            val type = (j["type"] as? JsonPrimitive)?.contentOrNull
            val st = j["state"]
            when (f) {
                is AnimeFilter.Separator, is AnimeFilter.Header -> {}
                is AnimeFilter.Text -> if (type == "text") (st as? JsonPrimitive)?.contentOrNull?.let { f.state = it }
                is AnimeFilter.CheckBox -> if (type == "checkbox") (st as? JsonPrimitive)?.booleanOrNull?.let { f.state = it }
                is AnimeFilter.TriState -> if (type == "tristate") (st as? JsonPrimitive)?.intOrNull?.let { if (it in 0..2) f.state = it }
                is AnimeFilter.Select<*> -> if (type == "select") (st as? JsonPrimitive)?.intOrNull?.let { if (it >= 0 && it < f.values.size) f.state = it }
                is AnimeFilter.Sort -> if (type == "sort") {
                    val idx = (j["index"] as? JsonPrimitive)?.intOrNull
                    val asc = (j["ascending"] as? JsonPrimitive)?.booleanOrNull ?: false
                    f.state = if (idx != null && idx >= 0 && idx < f.values.size) AnimeFilter.Sort.Selection(idx, asc) else null
                }
                is AnimeFilter.Group<*> -> if (type == "group") (j["filters"] as? JsonArray)?.let { applyFilters(f.state.filterIsInstance<AnimeFilter<*>>(), it) }
            }
        }
    }

    // ---- settings
    private fun screen(src: AnimeSource): androidx.preference.PreferenceScreen? {
        val cs = src as? ConfigurableAnimeSource ?: return null
        val screen = androidx.preference.PreferenceScreen(android.app.Application.instance, cs.getSourcePreferences())
        cs.setupPreferenceScreen(screen)
        return screen
    }

    /** Configurable, as Aniyomi decides it (see Runner's hasSettings). */
    private fun hasSettings(src: AnimeSource): Boolean = src is ConfigurableAnimeSource

    // ---- tokens: everything a later command needs, so nothing is kept in the module between commands
    private val b64e get() = java.util.Base64.getUrlEncoder().withoutPadding()
    private val b64d get() = java.util.Base64.getUrlDecoder()

    private fun pack(prefix: String, o: JsonObject): String = prefix + "|" + b64e.encodeToString(o.toString().toByteArray(Charsets.UTF_8))

    private fun unpack(prefix: String, token: String): JsonObject {
        if (!token.startsWith("$prefix|")) error("not a $prefix token")
        return Json.parseToJsonElement(String(b64d.decode(token.substring(prefix.length + 1)), Charsets.UTF_8)) as JsonObject
    }

    private fun headersJson(h: Headers?): JsonObject = buildJsonObject { if (h != null) for (i in 0 until h.size) put(h.name(i), h.value(i)) }

    private fun tracksJson(l: List<Track>): JsonArray = buildJsonArray { for (t in l) add(buildJsonObject { put("url", t.url); put("lang", t.lang) }) }

    private fun videoToJson(v: Video): JsonObject = buildJsonObject {
        put("token", pack("v", buildJsonObject {
            put("u", v.videoUrl); put("t", v.videoTitle); put("p", v.preferred); put("i", v.internalData); put("n", v.initialized); put("g", v.videoPageUrl)
            put("h", headersJson(v.headers)); put("s", tracksJson(v.subtitleTracks)); put("a", tracksJson(v.audioTracks))
            v.resolution?.let { put("r", it) }; v.bitrate?.let { put("b", it) }
        }))
        put("title", v.videoTitle)
        put("url", v.videoUrl)
        put("preferred", v.preferred)
        put("headers", headersJson(v.headers))
        put("subtitles", tracksJson(v.subtitleTracks))
        put("audio", tracksJson(v.audioTracks))
        put("detail", "")
    }

    private fun tracksOf(a: JsonElement?): List<Track> = (a as? JsonArray)?.mapNotNull { e ->
        val o = e as? JsonObject ?: return@mapNotNull null
        Track((o["url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null, (o["lang"] as? JsonPrimitive)?.contentOrNull ?: "")
    } ?: emptyList()

    private fun videoOf(o: JsonObject): Video {
        val hb = Headers.Builder()
        (o["h"] as? JsonObject)?.forEach { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { hb.add(k, it) } }
        return Video(
            videoUrl = (o["u"] as? JsonPrimitive)?.contentOrNull ?: "",
            videoTitle = (o["t"] as? JsonPrimitive)?.contentOrNull ?: "",
            resolution = (o["r"] as? JsonPrimitive)?.intOrNull,
            bitrate = (o["b"] as? JsonPrimitive)?.intOrNull,
            headers = hb.build(),
            preferred = (o["p"] as? JsonPrimitive)?.booleanOrNull ?: false,
            subtitleTracks = tracksOf(o["s"]),
            audioTracks = tracksOf(o["a"]),
            internalData = (o["i"] as? JsonPrimitive)?.contentOrNull ?: "",
            initialized = (o["n"] as? JsonPrimitive)?.booleanOrNull ?: false,
        ).also { it.videoPageUrl = (o["g"] as? JsonPrimitive)?.contentOrNull ?: "" }
    }


    // ---- the video to start with: the extension's own mark when it gives one, else by its own quality setting, else its own first video
    /** The values of the extension's list settings that name a quality, the "preferred" ones first. */
    private fun qualitySettings(src: AnimeSource): List<String> {
        val screen = try { screen(src) } catch (t: Throwable) { null } ?: return emptyList()
        val lists = Contract.rows(screen).filterIsInstance<androidx.preference.ListPreference>().filter { (it.key ?: "").contains("quality", ignoreCase = true) }
        return lists.sortedByDescending { (it.key ?: "").contains("pref", ignoreCase = true) }.mapNotNull { it.value }
    }

    private fun matchesQuality(v: Video, want: String): Boolean {
        if (want.isEmpty()) return false
        val digits = want.filter { it.isDigit() }
        if (digits.isNotEmpty()) return v.resolution?.toString() == digits || v.videoTitle.contains(digits)
        return v.videoTitle.contains(want, ignoreCase = true)
    }

    /** Marks one video of [lists] as preferred (unless the extension already marked one); returns the lists. */
    private fun withPreferred(src: AnimeSource, lists: List<List<Video>>): List<List<Video>> {
        val all = lists.flatten()
        if (all.isEmpty() || all.any { it.preferred }) return lists
        val pick = qualitySettings(src).firstNotNullOfOrNull { want -> all.firstOrNull { matchesQuality(it, want) } } ?: all.first()
        return lists.map { l -> l.map { v -> if (v === pick) v.copy(preferred = true).also { it.videoPageUrl = v.videoPageUrl } else v } }
    }

    private fun hosterToJson(h: Hoster, shown: List<Video>? = h.videoList): JsonObject = buildJsonObject {
        val list = if (h.videoList == null) null else shown
        put("name", if (h.hosterName.isEmpty() || h.hosterName == Hoster.NO_HOSTER_LIST) "Direct" else h.hosterName)
        put("token", pack("h", buildJsonObject { put("u", h.hosterUrl); put("n", h.hosterName); put("d", h.internalData) }))
        put("lazy", list == null)
        put("videos", buildJsonArray { if (list != null) for (v in list) add(videoToJson(v)) })
    }

    private fun feed(out: StringBuilder, animes: List<SAnime>, hasNext: Boolean) {
        out.append("hasNextPage\t").append(hasNext).append('\n')
        for (a in animes) out.append(esc(a.url)).append('\t').append(esc(a.title)).append('\t').append(esc(a.thumbnail_url)).append('\n')
    }

    fun run(cmd: String): String {
        val parts = cmd.split(' ', limit = 3)
        val out = StringBuilder()
        when (parts[0]) {
            "version" -> out.append("4\n")
            "sources" -> sources.forEach {
                val site = (it as? AnimeHttpSource)?.let { s -> runCatching { s.baseUrl }.getOrNull() } ?: ""
                val latest = (it as? AnimeCatalogueSource)?.supportsLatest ?: false
                out.append(it.id).append('\t').append(it.lang).append('\t').append(esc(it.name)).append('\t').append(latest).append('\t')
                    .append(esc(site)).append('\t').append(hasSettings(it)).append("\tanime\n")
            }
            "popular", "latest", "search" -> {
                val src = source(parts[1]) as? AnimeCatalogueSource ?: error("not a catalogue source")
                val page = when (parts[0]) {
                    "popular" -> runSync { src.getPopularAnime(parts[2].toInt()) }
                    "latest" -> runSync { src.getLatestUpdates(parts[2].toInt()) }
                    else -> {
                        val f = parts[2].split('\t', limit = 3)
                        val list = src.getFilterList()
                        val given = f.getOrElse(2) { "" }
                        if (given.isNotBlank()) applyFilters(list, Contract.parseFilterArray(given))
                        runSync { src.getSearchAnime(f[0].toInt(), f.getOrElse(1) { "" }, list) }
                    }
                }
                feed(out, page.animes, page.hasNextPage)
            }
            "filters" -> out.append(filtersToJson((source(parts[1]) as? AnimeCatalogueSource)?.getFilterList() ?: AnimeFilterList()).toString()).append('\n')
            "settings" -> {
                val screen = screen(source(parts[1]))
                out.append(if (screen == null) "[]" else Contract.settingsToJson(screen).toString()).append('\n')
            }
            "setsetting" -> {
                val screen = screen(source(parts[1])) ?: error("this source has no settings")
                val kv = parts[2].split('\t', limit = 2)
                Contract.setSetting(screen, kv[0], kv.getOrElse(1) { "" })
            }
            "image", "cover" -> {
                // "cover <lang> <url>" or "image <lang> <index>\t<page url>\t<image url>": the request the app should send for the
                // picture (the source's headers, and its cookies for that address), the same answer as for manga sources.
                val src = source(parts[1]) as? AnimeHttpSource ?: error("not a web source")
                val address = if (parts[0] == "image") parts[2].split('\t').let { f -> f.getOrElse(2) { "" }.ifEmpty { f.getOrElse(1) { "" } } } else parts[2]
                val req = okhttp3.Request.Builder().url(address).headers(src.headers).build()
                out.append("url\t").append(esc(req.url.toString())).append('\n')
                for (i in 0 until req.headers.size) out.append("header\t").append(esc(req.headers.name(i))).append('\t').append(esc(req.headers.value(i))).append('\n')
                if (req.header("Cookie") == null) {
                    val cookies = src.client.cookieJar().loadForRequest(req.url)
                    if (cookies.isNotEmpty()) out.append("header\tCookie\t").append(esc(cookies.joinToString("; ") { "${it.name}=${it.value}" })).append('\n')
                }
            }
            "weburl" -> {
                // "weburl <lang> <url>\t<title>": the title's page on its site, as the source builds it.
                val (u, t) = urlAndTitle(parts[2])
                val src = source(parts[1]) as? AnimeHttpSource ?: error("not a web source")
                out.append("url\t").append(esc(src.getAnimeUrl(animeWithUrl(u, t)))).append('\n')
            }
            "details", "details2" -> {
                val (u, t) = if (parts[0] == "details2") urlAndTitle(parts[2]) else parts[2] to ""
                val a = runSync { source(parts[1]).getAnimeDetails(animeWithUrl(u, t)) }
                // An extension may answer with only the fields it fills in (the app keeps the title it already has):
                // reading a title it never set is "not there", not an error.
                out.append("title\t").append(esc(try { a.title } catch (e: UninitializedPropertyAccessException) { "" })).append('\n')
                out.append("author\t").append(esc(a.author)).append('\n')
                out.append("artist\t").append(esc(a.artist)).append('\n')
                out.append("status\t").append(a.status).append('\n')
                out.append("genre\t").append(esc(a.genre)).append('\n')
                out.append("thumbnail\t").append(esc(a.thumbnail_url)).append('\n')
                out.append("description\t").append(esc(a.description)).append('\n')
            }
            "episodes", "episodes2" -> {
                val (u, t) = if (parts[0] == "episodes2") urlAndTitle(parts[2]) else parts[2] to ""
                var eps: List<SEpisode> = runSync { source(parts[1]).getEpisodeList(animeWithUrl(u, t)) }
                // newest first: by episode number when every episode has one, else the extension's own order
                if (eps.isNotEmpty() && eps.all { it.episode_number >= 0f }) eps = eps.sortedByDescending { it.episode_number }
                for (e in eps) out.append(esc(e.url)).append('\t').append(esc(e.name)).append('\t').append(e.episode_number).append('\t')
                    .append(e.date_upload).append('\t').append(esc(e.scanlator)).append('\n')
            }
            "videos" -> {
                val ep = SEpisode.create().apply { url = parts[2]; name = "" }
                val src = source(parts[1])
                val hosters = runSync { src.getHosterList(ep) }
                val marked = withPreferred(src, hosters.map { it.videoList ?: emptyList() })
                out.append(buildJsonArray { for ((i, h) in hosters.withIndex()) add(hosterToJson(h, marked[i])) }.toString()).append('\n')
            }
            "hoster" -> {
                val t = unpack("h", parts[2])
                val h = Hoster(
                    hosterUrl = (t["u"] as? JsonPrimitive)?.contentOrNull ?: "", hosterName = (t["n"] as? JsonPrimitive)?.contentOrNull ?: "",
                    videoList = null, internalData = (t["d"] as? JsonPrimitive)?.contentOrNull ?: "", lazy = true,
                )
                val src = source(parts[1])
                val vs = withPreferred(src, listOf(runSync { src.getVideoList(h) }))[0]
                out.append(buildJsonArray { for (v in vs) add(videoToJson(v)) }.toString()).append('\n')
            }
            "resolve" -> {
                val v = videoOf(unpack("v", parts[2]))
                val src = source(parts[1])
                val done = (src as? AnimeHttpSource)?.let { s -> runSync { s.resolveVideo(v) } } ?: v
                out.append(videoToJson(done ?: error("the source could not resolve this video")).toString()).append('\n')
            }
            else -> out.append("unknown command\n")
        }
        return out.toString()
    }
}
