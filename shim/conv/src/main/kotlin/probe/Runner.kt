@file:OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)

package probe

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.async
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
import kotlin.coroutines.CoroutineContext

/** Single-threaded event loop: the module has one thread; host calls block. */
class LoopDispatcher : CoroutineDispatcher(), Delay {
    val queue = ArrayDeque<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) { queue.addLast(block) }
    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        if (timeMillis > 0) Host.sleep(timeMillis)
        queue.addLast(Runnable { continuation.resume(Unit) { _, _, _ -> } })
    }
    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle =
        DisposableHandle { }
}

/** Immediate single-thread dispatcher for Dispatchers.IO and Dispatchers.Default, implementing Delay so withTimeoutOrNull stays single-threaded. */
object ImmediateDispatcher : CoroutineDispatcher(), Delay {
    override fun isDispatchNeeded(context: CoroutineContext): Boolean = false
    override fun dispatch(context: CoroutineContext, block: Runnable) { block.run() }
    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        if (timeMillis > 0) Host.sleep(timeMillis)
        continuation.resume(Unit) { _, _, _ -> }
    }
    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle =
        DisposableHandle { }
}

/** Immediate single-thread MainCoroutineDispatcher for extensions calling Dispatchers.Main / Main.immediate. */
object ImmediateMainDispatcher : MainCoroutineDispatcher(), Delay {
    override val immediate: MainCoroutineDispatcher get() = this
    override fun isDispatchNeeded(context: CoroutineContext): Boolean = false
    override fun dispatch(context: CoroutineContext, block: Runnable) { block.run() }
    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) =
        ImmediateDispatcher.scheduleResumeAfterDelay(timeMillis, continuation)
    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle =
        ImmediateDispatcher.invokeOnTimeout(timeMillis, block, context)
}

fun <T> runSync(block: suspend CoroutineScope.() -> T): T {
    val loop = LoopDispatcher()
    val deferred = CoroutineScope(loop).async { block() }
    while (!deferred.isCompleted) {
        val task = loop.queue.removeFirstOrNull() ?: error("event loop empty but the call did not finish")
        task.run()
    }
    return deferred.getCompleted()
}

/** Runtime 3: filters and settings as the app reads them (the format the app reads, checked by
 *  holoconv/contract.py). */
object Contract {
    // ---- filters
    fun filtersToJson(list: List<Filter<*>>): JsonArray = buildJsonArray {
        for (f in list) add(filterToJson(f))
    }

    private fun filterToJson(f: Filter<*>): JsonObject = buildJsonObject {
        when (f) {
            is Filter.Separator -> put("type", "separator")
            is Filter.Header -> { put("type", "header"); put("name", f.name) }
            is Filter.Text -> { put("type", "text"); put("name", f.name); put("state", f.state) }
            is Filter.CheckBox -> { put("type", "checkbox"); put("name", f.name); put("state", f.state) }
            is Filter.TriState -> { put("type", "tristate"); put("name", f.name); put("state", f.state) }
            is Filter.Select<*> -> {
                put("type", "select"); put("name", f.name)
                putJsonArray("values") { for (v in f.values) add(JsonPrimitive(v.toString())) }
                put("state", f.state)
            }
            is Filter.Sort -> {
                put("type", "sort"); put("name", f.name)
                putJsonArray("values") { for (v in f.values) add(JsonPrimitive(v)) }
                val sel = f.state
                put("index", if (sel == null) JsonNull else JsonPrimitive(sel.index))
                put("ascending", sel?.ascending ?: false)
            }
            is Filter.Group<*> -> {
                put("type", "group"); put("name", f.name)
                put("filters", filtersToJson(f.state.filterIsInstance<Filter<*>>()))
            }
        }
    }

    /** Parses the person's filter array. Escaped text (\\t, \\n, \\\\ as in the other tab fields) is accepted too. */
    fun parseFilterArray(text: String): JsonArray {
        val t = text.trim()
        val el: JsonElement = try { Json.parseToJsonElement(t) } catch (e: Exception) {
            try { Json.parseToJsonElement(t.replace("\\\\", "\\")) } catch (e2: Exception) { throw IllegalArgumentException("the filters are not valid JSON: ${e.message}") }
        }
        return el as? JsonArray ?: throw IllegalArgumentException("the filters are not a JSON array")
    }

    /** Puts the person's states onto a fresh filter list, by position; an entry that is missing or of another
     *  kind leaves that filter at its default. */
    fun applyFilters(list: List<Filter<*>>, arr: JsonArray) {
        for ((i, f) in list.withIndex()) {
            val j = arr.getOrNull(i) as? JsonObject ?: continue
            val type = (j["type"] as? JsonPrimitive)?.contentOrNull
            val st = j["state"]
            when (f) {
                is Filter.Separator, is Filter.Header -> {}
                is Filter.Text -> if (type == "text") (st as? JsonPrimitive)?.contentOrNull?.let { f.state = it }
                is Filter.CheckBox -> if (type == "checkbox") (st as? JsonPrimitive)?.booleanOrNull?.let { f.state = it }
                is Filter.TriState -> if (type == "tristate") (st as? JsonPrimitive)?.intOrNull?.let { if (it in 0..2) f.state = it }
                is Filter.Select<*> -> if (type == "select") (st as? JsonPrimitive)?.intOrNull?.let { if (it >= 0 && it < f.values.size) f.state = it }
                is Filter.Sort -> if (type == "sort") {
                    val idx = (j["index"] as? JsonPrimitive)?.intOrNull
                    val asc = (j["ascending"] as? JsonPrimitive)?.booleanOrNull ?: false
                    f.state = if (idx != null && idx >= 0 && idx < f.values.size) Filter.Sort.Selection(idx, asc) else null
                }
                is Filter.Group<*> -> if (type == "group") (j["filters"] as? JsonArray)?.let { applyFilters(f.state.filterIsInstance<Filter<*>>(), it) }
            }
        }
    }

    // ---- settings
    /** A fresh settings screen of the source (built the way the app would when the person opens it), or null. */
    fun screen(src: Source): androidx.preference.PreferenceScreen? {
        val cs = src as? eu.kanade.tachiyomi.source.ConfigurableSource ?: return null
        val screen = androidx.preference.PreferenceScreen(android.app.Application.instance, cs.getSourcePreferences())
        cs.setupPreferenceScreen(screen)
        return screen
    }

    /**
     * True when the source has settings, decided the way Mihon decides it: by being configurable. Building the
     * screen to count its rows ran the source's own setup, which can visit the site (MangaDot reads its whole tag
     * list there), once per language, so listing a many-language source ran out of time.
     */
    fun hasSettings(src: Source): Boolean = src is eu.kanade.tachiyomi.source.ConfigurableSource

    internal fun rows(group: androidx.preference.PreferenceGroup): List<androidx.preference.Preference> {
        val out = ArrayList<androidx.preference.Preference>()
        for (i in 0 until group.preferenceCount) {
            val p = group.getPreference(i)
            if (!p.isVisible) continue
            out.add(p)
            if (p is androidx.preference.PreferenceGroup) out.addAll(rows(p))
        }
        return out
    }

    private fun texts(a: Array<out CharSequence>?): List<String> = a?.map { it.toString() } ?: emptyList()

    fun settingsToJson(screen: androidx.preference.PreferenceScreen): JsonArray = buildJsonArray {
        for (p in rows(screen)) add(buildJsonObject {
            val kind = when (p) {
                is androidx.preference.PreferenceGroup -> "group"
                is androidx.preference.TwoStatePreference -> "switch"
                is androidx.preference.ListPreference -> "list"
                is androidx.preference.MultiSelectListPreference -> "multi"
                is androidx.preference.EditTextPreference -> "text"
                else -> "info"
            }
            put("kind", kind)
            put("key", p.key ?: "")
            put("title", p.title?.toString() ?: "")
            put("summary", p.summary?.toString() ?: "")
            put("enabled", p.isEnabled)
            when (p) {
                is androidx.preference.TwoStatePreference -> put("value", p.isChecked)
                is androidx.preference.ListPreference -> put("value", p.value ?: "")
                is androidx.preference.MultiSelectListPreference -> putJsonArray("value") { for (v in p.values) add(JsonPrimitive(v)) }
                is androidx.preference.EditTextPreference -> put("value", p.text ?: "")
                else -> put("value", JsonNull)
            }
            val ents = when (p) { is androidx.preference.ListPreference -> p; else -> null }
            val mul = p as? androidx.preference.MultiSelectListPreference
            putJsonArray("entries") { for (e in texts(ents?.entries ?: mul?.entries)) add(JsonPrimitive(e)) }
            putJsonArray("values") { for (e in texts(ents?.entryValues ?: mul?.entryValues)) add(JsonPrimitive(e)) }
        })
    }

    /** `setsetting`: the person changed the row [key] to [valueJson]. As on Android, the extension's change listener
     *  may refuse; otherwise the value is saved to the source's preferences. */
    fun setSetting(screen: androidx.preference.PreferenceScreen, key: String, valueJson: String) {
        val p = screen.findPreference(key) ?: throw IllegalArgumentException("no setting with the key $key")
        val v = try { Json.parseToJsonElement(valueJson.trim()) } catch (e: Exception) { throw IllegalArgumentException("the value is not valid JSON: ${e.message}") }
        val newValue: Any = when (p) {
            is androidx.preference.TwoStatePreference -> (v as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: throw IllegalArgumentException("$key takes true or false")
            is androidx.preference.ListPreference, is androidx.preference.EditTextPreference ->
                (v as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw IllegalArgumentException("$key takes a string")
            is androidx.preference.MultiSelectListPreference -> {
                val arr = v as? JsonArray ?: throw IllegalArgumentException("$key takes a list of strings")
                val set = LinkedHashSet<String>()
                for (e in arr) set.add((e as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw IllegalArgumentException("$key takes a list of strings"))
                set
            }
            else -> throw IllegalArgumentException("$key can not be changed")
        }
        if (!p.isEnabled) return
        p.change(newValue)
    }
}

object Runner {
    // The extension class named by the APK manifest (probe.EntryClass is generated per extension): a SourceFactory or one Source.
    private val sources: List<Source> by lazy {
        when (val entry: Any = probe.EntryClass.create()) {
            is eu.kanade.tachiyomi.source.SourceFactory -> entry.createSources()
            is Source -> listOf(entry)
            else -> error("unknown entry class")
        }
    }

    private fun source(lang: String): Source = sources.firstOrNull { it.lang == lang } ?: error("no source for lang $lang")

    private fun esc(s: String?): String {
        if (s == null || s.isEmpty()) return ""
        val n = s.length
        var first = -1
        for (i in 0 until n) {
            val c = s[i]
            if (c == '\\' || c == '\t' || c == '\n') { first = i; break }
        }
        if (first < 0) return s
        val sb = StringBuilder(n + 8)
        sb.append(s, 0, first)
        for (i in first until n) {
            when (val c = s[i]) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun encodeMemoUrl(url: String?, memo: JsonObject): String {
        val u = url ?: ""
        if (memo.isEmpty()) return u
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(memo.toString().encodeToByteArray())
        return "$u#holo_memo=$b64"
    }

    private fun decodeMemoUrl(raw: String): Pair<String, JsonObject> {
        val idx = raw.lastIndexOf("#holo_memo=")
        if (idx < 0) return raw to JsonObject(emptyMap())
        val base = raw.substring(0, idx)
        val b64 = raw.substring(idx + 11)
        val memo = runCatching {
            Json.parseToJsonElement(java.util.Base64.getUrlDecoder().decode(b64).decodeToString()) as? JsonObject
        }.getOrNull() ?: JsonObject(emptyMap())
        return base to memo
    }

    private fun mangaWithUrl(url: String, title: String = ""): SManga {
        val (u, m) = decodeMemoUrl(url)
        return SManga.create().apply { this.url = u; this.title = title; this.memo = m }
    }

    private fun urlAndTitle(arg: String): Pair<String, String> {
        val f = arg.split('\t', limit = 2)
        return f[0] to f.getOrElse(1) { "" }
    }

    private fun isDefaultInterceptor(i: okhttp3.Interceptor): Boolean = when {
        i is eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor -> true
        i is eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor -> true
        i is eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor -> true
        i is okhttp3.CompressionInterceptor -> true
        else -> {
            val n = i::class.java.name
            n.endsWith("RateLimitInterceptor") || n.endsWith(".BrotliInterceptor") || n.endsWith(".HttpLoggingInterceptor")
        }
    }

    private fun customInterceptors(src: eu.kanade.tachiyomi.source.online.HttpSource): Pair<List<okhttp3.Interceptor>, List<okhttp3.Interceptor>> =
        src.client.interceptors().filter { !isDefaultInterceptor(it) } to
            src.client.networkInterceptors().filter { !isDefaultInterceptor(it) }

    private fun hasCustomInterceptors(src: eu.kanade.tachiyomi.source.online.HttpSource): Boolean {
        val (a, n) = customInterceptors(src)
        return a.isNotEmpty() || n.isNotEmpty()
    }

    private val resolvedImageUrls = HashMap<String, String>()

    private fun resolvePage(src: eu.kanade.tachiyomi.source.online.HttpSource, spec: String, forBytes: Boolean): eu.kanade.tachiyomi.source.model.Page {
        val f = spec.split('\t')
        val idx = f[0].toInt()
        val pageUrl = f.getOrElse(1) { "" }
        var imgUrl = f.getOrElse(2) { "" }.ifEmpty { null }
        if (imgUrl == null && pageUrl.isNotEmpty()) {
            val cacheKey = "${src.id}\t$idx\t$pageUrl"
            imgUrl = if (forBytes) {
                resolvedImageUrls.remove(cacheKey)
            } else {
                null
            } ?: runSync {
                src.getImageUrl(eu.kanade.tachiyomi.source.model.Page(idx, pageUrl, null))
            }
            if (!forBytes && hasCustomInterceptors(src)) {
                if (resolvedImageUrls.size >= 64) resolvedImageUrls.clear()
                resolvedImageUrls[cacheKey] = imgUrl
            }
        }
        return eu.kanade.tachiyomi.source.model.Page(idx, pageUrl, imgUrl)
    }

    fun runBytes(cmd: String): ByteArray {
        val parts = cmd.split(' ', limit = 3)
        if (parts[0] != "image_bytes") error("unknown binary command: ${parts[0]}")
        val src = source(parts[1]) as? eu.kanade.tachiyomi.source.online.HttpSource ?: error("not a web source")
        val req = src.holoImageRequest(resolvePage(src, parts[2], true))
        val resp = src.client.newCall(req).execute()
        try {
            if (!resp.isSuccessful) throw java.io.IOException("HTTP error ${resp.code}")
            return resp.body.bytes()
        } finally {
            resp.close()
        }
    }

    fun run(cmd: String): String {
        val parts = cmd.split(' ', limit = 3)
        val out = StringBuilder()
        when (parts[0]) {
            "version" -> out.append("4\n")
            "sources" -> sources.forEach {
                val site = (it as? eu.kanade.tachiyomi.source.online.HttpSource)?.let { s -> runCatching { s.baseUrl }.getOrNull() } ?: ""
                out.append(it.id).append('\t').append(it.lang).append('\t').append(esc(it.name)).append('\t').append(it.supportsLatest).append('\t').append(esc(site)).append('\t').append(Contract.hasSettings(it)).append('\n')
            }
            "popular", "latest", "search" -> {
                val src = source(parts[1])
                val page = when (parts[0]) {
                    "popular" -> runSync { src.getPopularManga(parts[2].toInt()) }
                    "latest" -> runSync { src.getLatestUpdates(parts[2].toInt()) }
                    else -> {
                        // "search <lang> <page>\t<query>[\t<filters json>]"
                        val f = parts[2].split('\t', limit = 3)
                        val n = f[0].toInt()
                        val q = f.getOrElse(1) { "" }
                        val list = src.getFilterList()
                        val given = f.getOrElse(2) { "" }
                        if (given.isNotBlank()) Contract.applyFilters(list, Contract.parseFilterArray(given))
                        runSync { src.getSearchManga(n, q, list) }
                    }
                }
                out.append("hasNextPage\t").append(page.hasNextPage).append('\n')
                for (m in page.mangas) out.append(esc(encodeMemoUrl(m.url, m.memo))).append('\t').append(esc(m.title)).append('\t').append(esc(m.thumbnail_url)).append('\n')
            }
            "image", "cover" -> {
                // "image <lang> <index>\t<page url>\t<image url>" or "cover <lang> <url>": the request the
                // app should send for the picture, with the source's headers and its cookies for that address.
                val src = source(parts[1]) as? eu.kanade.tachiyomi.source.online.HttpSource ?: error("not a web source")
                val baseReq = if (parts[0] == "image") {
                    src.holoImageRequest(resolvePage(src, parts[2], false))
                } else {
                    okhttp3.Request.Builder().url(parts[2]).headers(src.headers).build()
                }
                val (customApp, customNet) = customInterceptors(src)
                val probe = okhttp3.dryRunImageInterceptors(src.client, baseReq, customApp, customNet)
                val req = probe.request
                out.append("url\t").append(esc(req.url.toString())).append('\n')
                for (i in 0 until req.headers.size) out.append("header\t").append(esc(req.headers.name(i))).append('\t').append(esc(req.headers.value(i))).append('\n')
                if (req.header("Cookie") == null) {
                    val cookies = src.client.cookieJar().loadForRequest(req.url)
                    if (cookies.isNotEmpty()) out.append("header\tCookie\t").append(esc(cookies.joinToString("; ") { "${it.name}=${it.value}" })).append('\n')
                }
                if (probe.needsIntercept) {
                    out.append("intercept\ttrue\n")
                }
            }
            "weburl" -> {
                // "weburl <lang> <url>\t<title>": the title's page on its site, as the source builds it.
                val (u, t) = urlAndTitle(parts[2])
                val src = source(parts[1]) as? eu.kanade.tachiyomi.source.online.HttpSource ?: error("not a web source")
                out.append("url\t").append(esc(src.getMangaUrl(mangaWithUrl(u, t)))).append('\n')
            }
            "details", "details2" -> {
                val (u, t) = if (parts[0] == "details2") urlAndTitle(parts[2]) else parts[2] to ""
                val m = runSync { source(parts[1]).getMangaUpdate(mangaWithUrl(u, t), emptyList(), true, false).resolveManga() }
                out.append("title\t").append(esc(m.title)).append('\n')
                out.append("author\t").append(esc(m.author)).append('\n')
                out.append("artist\t").append(esc(m.artist)).append('\n')
                out.append("status\t").append(m.status).append('\n')
                out.append("genre\t").append(esc(m.genre)).append('\n')
                out.append("thumbnail\t").append(esc(m.thumbnail_url)).append('\n')
                out.append("description\t").append(esc(m.description)).append('\n')
            }
            "chapters", "chapters2" -> {
                val (u, t) = if (parts[0] == "chapters2") urlAndTitle(parts[2]) else parts[2] to ""
                val chapters = runSync { source(parts[1]).getMangaUpdate(mangaWithUrl(u, t), emptyList(), false, true).resolveChapters() }
                for (c in chapters) out.append(esc(encodeMemoUrl(c.url, c.memo))).append('\t').append(esc(c.name)).append('\t').append(c.chapter_number).append('\t').append(c.date_upload).append('\t').append(esc(c.scanlator)).append('\n')
            }
            "pages" -> {
                val (cu, cm) = decodeMemoUrl(parts[2])
                val ch = eu.kanade.tachiyomi.source.model.SChapter.create().apply { url = cu; name = ""; memo = cm }
                val src = source(parts[1])
                val pages = runSync { src.getPageList(ch) }
                for (p in pages) {
                    out.append(p.index).append('\t').append(esc(p.url)).append('\t').append(esc(p.imageUrl)).append('\n')
                }
            }
            "filters" -> out.append(Contract.filtersToJson(source(parts[1]).getFilterList()).toString()).append('\n')
            "settings" -> {
                val screen = Contract.screen(source(parts[1]))
                out.append(if (screen == null) "[]" else Contract.settingsToJson(screen).toString()).append('\n')
            }
            "setsetting" -> {
                // "setsetting <lang> <key>\t<value json>"
                val screen = Contract.screen(source(parts[1])) ?: error("this source has no settings")
                val kv = parts[2].split('\t', limit = 2)
                Contract.setSetting(screen, kv[0], kv.getOrElse(1) { "" })
            }
            else -> out.append("unknown command\n")
        }
        return out.toString()
    }
}
