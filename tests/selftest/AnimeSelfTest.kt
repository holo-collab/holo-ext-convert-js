package selftest

import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import okhttp3.Headers
import okhttp3.Request
import okhttp3.Response

/** A fake anime extension for the anime part of the self-test (holoconv/selftest.py, anime part): no network, canned
 *  answers, every kind of video server (direct, lazy, unresolved), filters and settings. */
class AnimeSelfTestSource : AnimeHttpSource(), ConfigurableAnimeSource {
    override val name = "animetest"
    override val lang = "en"
    override val id = 2L
    override val baseUrl = "https://animetest.invalid"

    private fun anime(url: String, title: String, thumb: String?) = SAnime.create().apply { this.url = url; this.title = title; thumbnail_url = thumb }

    class AuthorF : AnimeFilter.Text("Author")
    class SafeF : AnimeFilter.CheckBox("Safe only", true)
    class TagF(name: String) : AnimeFilter.TriState(name)
    class StatusF : AnimeFilter.Select<String>("Status", arrayOf("Any", "Ongoing", "Done"), 1)
    class OrderF : AnimeFilter.Sort("Order", arrayOf("Title", "Date"), null)
    class GenresF : AnimeFilter.Group<TagF>("Genres", listOf(TagF("Action"), TagF("Drama")))

    override fun getFilterList() = AnimeFilterList(AnimeFilter.Header("Filters can be combined"), AnimeFilter.Separator(), AuthorF(), SafeF(), TagF("Romance"), StatusF(), OrderF(), GenresF())

    override fun headersBuilder(): okhttp3.Headers.Builder = super.headersBuilder().add("Referer", "$baseUrl/")

    override fun setupPreferenceScreen(screen: androidx.preference.PreferenceScreen) {
        contractScreen(screen, getSourcePreferences())
        screen.addPreference(androidx.preference.ListPreference(screen.context).apply {
            key = "preferred_quality"; title = "Preferred quality"
            entries = arrayOf("480p", "720p", "1080p"); entryValues = arrayOf("480p", "720p", "1080p"); setDefaultValue("720p")
        })
    }

    private fun describe(list: List<AnimeFilter<*>>, out: MutableList<String>) {
        for (f in list) when (f) {
            is AnimeFilter.Header, is AnimeFilter.Separator -> {}
            is AnimeFilter.Group<*> -> describe(f.state.map { it as AnimeFilter<*> }, out)
            is AnimeFilter.Sort -> out.add("${f.name}=${f.state?.index ?: "none"}/${f.state?.ascending ?: "-"}")
            else -> out.add("${f.name}=${f.state}")
        }
    }

    // The app's loader wants every host import to be present (see SelfTest.kt): a module that never touches the network has none.
    private fun touchHost() {
        probe.Host.log("selftest")
        probe.Host.sleep(0)
        val prefs = android.app.Application.instance.getSharedPreferences("selftest", 0)
        prefs.edit().putString("k", "v").apply()
        prefs.getString("k", null)
        client.newCall(okhttp3.Request.Builder().url(baseUrl).build()).execute().close()
    }

    override suspend fun getPopularAnime(page: Int): AnimesPage {
        if (page == 99) touchHost()
        if (page in 90..98) return gapRows(page)
        return popular(page)
    }

    /** Stand-ins that anime extensions' shared libraries need: the names of a local web server, UUIDs from a name, scripts. */
    private fun gapRows(page: Int): AnimesPage {
        val rows = ArrayList<String>()
        when (page) {
            90 -> {
                var calls = 0
                probe.JsHost.engine = probe.JsEngine { script, _ ->
                    calls++
                    check(script.contains("window") && script.contains("svg"))
                    "{\"ok\":true,\"value\":[false,{\"sig\":42}]}"
                }
                val cx = probe.rhino.Context.enter()
                try {
                    val scope = cx.initSafeStandardObjects()
                    scope.put("window", scope, scope)
                    cx.evaluateString(scope, "window.svg={sig:42}", "JavaScript", 1, null)
                    val value = scope.get("svg", scope)
                    rows.add("object ${value is probe.rhino.NativeObject}")
                    rows.add("json ${probe.rhino.NativeJSON.stringify(cx, scope, value, null, null)}")
                    rows.add("calls $calls")
                } finally {
                    probe.rhino.Context.exit()
                    probe.JsHost.engine = null
                }
                rows.add("exited ${probe.rhino.Context.getCurrentContext() == null}")
            }
            97 -> {
                val s = java.net.ServerSocket()
                s.reuseAddress = true
                rows.add("closed=${s.isClosed}")
                try { s.bind(java.net.InetSocketAddress(0)); rows.add("bound") } catch (e: java.io.IOException) { rows.add("bind refused: ${e.message}") }
                s.close()
                rows.add("closed=${s.isClosed}")
                rows.add("socket closed=${java.net.Socket().isClosed}")
            }
            92 -> {
                val f = java.util.concurrent.FutureTask<String> { "task done" }
                rows.add("future ${f.isDone}")
                f.run()
                rows.add("future ${f.isDone} ${f.get()}")
                val bad = java.util.concurrent.FutureTask<String> { throw IllegalStateException("inside") }
                bad.run()
                try { bad.get() } catch (e: java.util.concurrent.ExecutionException) { rows.add("future failed: ${e.cause?.message}") }
                rows.add("ssl ${(javax.net.ssl.SSLHandshakeException("x") as java.io.IOException).message}")
                val lock = java.util.concurrent.locks.StampedLock()
                val stamp = lock.tryOptimisticRead()
                rows.add("stamped ${lock.validate(stamp)}")
                rows.add("curve ${java.security.spec.ECGenParameterSpec("secp256r1").name}")
                rows.add("perm ${java.security.AllPermission().name}")
                rows.add("names ${javax.lang.model.SourceVersion.isKeyword("class")} ${javax.lang.model.SourceVersion.isIdentifier("a1")} ${javax.lang.model.SourceVersion.isName("a.b")} ${javax.lang.model.SourceVersion.latestSupported().compareTo(javax.lang.model.SourceVersion.RELEASE_9) >= 0}")
                try { java.net.URL("https://a.invalid/x").openStream().close(); rows.add("no error") } catch (e: java.io.IOException) { rows.add("openStream: IOException") }
                try { java.net.ServerSocket(0, 50).close(); rows.add("no error") } catch (e: java.io.IOException) { rows.add("server ctor: IOException") }
                val resp = android.webkit.WebResourceResponse("text/plain", "utf-8", 404, "Not Found", mapOf("A" to "b"), java.io.ByteArrayInputStream(ByteArray(0)))
                rows.add("response ${resp.statusCode} ${resp.reasonPhrase} ${resp.responseHeaders["A"]} ${resp.mimeType}")
                rows.add("ua ${android.webkit.WebSettings.getDefaultUserAgent(null).startsWith("Mozilla")}")
                val q = java.util.concurrent.ConcurrentLinkedQueue<String>(); q.add("a"); q.add("b")
                val ks = java.util.concurrent.ConcurrentHashMap.newKeySet<String>(); ks.add("k"); ks.add("k")
                rows.add("queue ${q.poll()} ${q.size} keyset ${ks.size}")
            }
            93 -> {
                // key pairs and thread groups (script engines on a big stack), then the web view
                try { java.security.KeyPairGenerator.getInstance("RSA").generateKeyPair(); rows.add("no error") } catch (e: IllegalStateException) { rows.add("keys: ${e.message}") }
                var ran = ""
                val th = Thread(ThreadGroup("A"), { ran += "ran" }, "thread_rhino", 8388608L)
                th.start(); th.join()
                rows.add("thread $ran")
                val seen = ArrayList<String>()
                val view = android.webkit.WebView(android.app.Application.instance)
                view.settings.javaScriptEnabled = true
                view.settings.userAgentString = "UA"
                view.webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldInterceptRequest(v: android.webkit.WebView, r: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? {
                        seen.add("${r.method} ${r.url} main=${r.isForMainFrame} ref=${r.requestHeaders["Referer"]}"); return null
                    }
                    override fun onPageFinished(v: android.webkit.WebView, url: String) { seen.add("finished $url") }
                    override fun onReceivedError(v: android.webkit.WebView, code: Int, d: String, u: String) { seen.add("error $d") }
                }
                view.loadDataWithBaseURL("https://ls.invalid/app", "<link rel=\"icon\" href=\"data:,\">", "text/html", "UTF-8", null)
                view.evaluateJavascript("localStorage.getItem(\"secret\")") { rows.add("ls1 $it") }
                view.evaluateJavascript("localStorage.setItem(\"secret\", \"tok\")") { rows.add("ls2 $it") }
                view.evaluateJavascript("localStorage.getItem(\"secret\")") { rows.add("ls3 $it") }
                view.evaluateJavascript("localStorage.removeItem(\"secret\")") { rows.add("ls4 $it") }
                view.evaluateJavascript("localStorage.getItem(\"secret\")") { rows.add("ls5 $it") }
                seen.clear()
                try { view.loadUrl("https://a.invalid/page"); rows.add("no error") } catch (e: IllegalStateException) { rows.add("webview: ${e.message}"); rows.add("challenge url ${probe.WebViewHost.challengeUrl}") }
                try { view.loadUrl("https://a.invalid/other"); rows.add("no error") } catch (e: IllegalStateException) { rows.add("again: ${e.message}") }
                probe.WebViewHost.engine = object : probe.WebViewEngine {
                    override fun load(url: String, headers: MutableMap<String, String>, ua: String, js: Boolean) =
                        if (url.endsWith("bad")) "{\"ok\":false,\"error\":\"boom\"}"
                        else "{\"ok\":true,\"finalUrl\":\"$url#done\",\"requests\":[{\"url\":\"https://a.invalid/x.m3u8\",\"method\":\"GET\",\"mainFrame\":false,\"headers\":{\"Referer\":\"https://a.invalid/\"}}]}"
                    override fun evaluate(script: String) = "{\"ok\":true,\"value\":{\"len\":${script.length}}}"
                }
                try {
                    view.loadUrl("https://a.invalid/page")
                    view.loadUrl("https://a.invalid/bad")
                    view.evaluateJavascript("abcd") { rows.add("script result $it") }
                } finally { probe.WebViewHost.engine = null }
                rows.addAll(seen)
            }
            98 -> {
                val h = android.os.Handler(android.os.Looper.getMainLooper())
                val v = android.webkit.WebView(null)
                var polled = "none"
                h.postDelayed({
                    v.evaluateJavascript("box.k + ':' + location.hostname + ':' + navigator.appCodeName") { polled = it }
                }, 500)
                rows.add("before $polled")
                v.loadDataWithBaseURL(
                    "https://inline.invalid/app",
                    "<script>const box={};</script><script type=\"module\">box.k='ok'; export{box as b};</script>",
                    "text/html", "UTF-8", null,
                )
                rows.add("after $polled")
                v.destroy()
                val v2 = android.webkit.WebView(null)
                try {
                    v2.loadDataWithBaseURL(
                        "https://turnstile.invalid/@waf/challenge",
                        "<script src=\"https://challenges.cloudflare.com/turnstile/v0/api.js\"></script>",
                        "text/html", "UTF-8", null,
                    )
                    rows.add("turnstile: no error")
                } catch (e: IllegalStateException) {
                    rows.add("turnstile: ${e.message}")
                }
                v2.destroy()
            }
            94 -> {
                val o = org.json.JSONObject("{\"a\":1,\"b\":[1,\"x\",null],\"c\":{\"d\":true,\"e\":2.5},\"s\":\"q\\\"t\"}")
                rows.add("a=${o.getInt("a")} s=${o.getString("s")} c.d=${o.getJSONObject("c").getBoolean("d")} e=${o.getJSONObject("c").optDouble("e")}")
                val b = o.getJSONArray("b")
                rows.add("b ${b.length()} ${b.getString(1)} ${b.isNull(2)} ${b.optInt(0)} ${b.optString(9, "dflt")}")
                rows.add("opt ${o.optString("nope", "none")} ${o.has("a")} ${o.has("nope")} ${o.keys().asSequence().toList()}")
                rows.add(o.toString())
                try { org.json.JSONObject("{broken"); rows.add("no error") } catch (e: org.json.JSONException) { rows.add("bad json: JSONException") }
                try { o.getString("nope"); rows.add("no error") } catch (e: org.json.JSONException) { rows.add("missing: ${e.message}") }
                rows.add(org.json.JSONArray("[1,2,[3]]").toString())
            }
            91 -> {
                val bi = android.icu.text.BreakIterator.getWordInstance()
                bi.setText(java.text.StringCharacterIterator("ab 12,"))
                val parts = StringBuilder()
                var start = bi.first()
                var end = bi.next()
                while (end != android.icu.text.BreakIterator.DONE) {
                    parts.append("[").append("ab 12,".substring(start, end)).append(":").append(bi.ruleStatus).append("]")
                    start = end
                    end = bi.next()
                }
                rows.add("words $parts")
                rows.add("norm " + android.icu.text.Normalizer2.getNFKCCasefoldInstance().normalize("\uFF21\uFF22c\u00A0\uFF38"))
                val coll = android.icu.text.Collator.getInstance() as android.icu.text.RuleBasedCollator
                coll.strength = android.icu.text.Collator.PRIMARY
                val search = android.icu.text.StringSearch("bc", java.text.StringCharacterIterator("ABCbc"), coll)
                rows.add("search ${search.first()} ${search.next()} ${search.next()} cmp ${coll.compare("a", "A")}")
                val it = java.text.StringCharacterIterator("xy")
                rows.add("iter ${it.first()}${it.next()}${if (it.next() == java.text.CharacterIterator.DONE) "done" else "more"}")
            }
            96 -> rows.add(java.util.UUID.nameUUIDFromBytes("hello".toByteArray()).toString())
            95 -> {
                probe.JsHost.engine = probe.JsEngine { _, _ -> "{\"ok\":false,\"error\":\"host refused\"}" }
                try { app.cash.quickjs.QuickJs.create().use { it.evaluate("1+2") } } catch (e: app.cash.quickjs.QuickJsException) { rows.add("refused: ${e.message}") }
                probe.JsHost.engine = probe.JsEngine { script, _ ->
                    when (script) {
                        "1+2" -> "{\"ok\":true,\"value\":3}"
                        "'abc'" -> "{\"ok\":true,\"value\":\"abc\"}"
                        "[1,'a',null]" -> "{\"ok\":true,\"value\":[1,\"a\",null]}"
                        "({k:1})" -> "{\"ok\":true,\"value\":{\"k\":1}}"
                        "1.5" -> "{\"ok\":true,\"value\":1.5}"
                        else -> "{\"ok\":false,\"error\":\"boom\"}"
                    }
                }
                try {
                    app.cash.quickjs.QuickJs.create().use { js ->
                        val i = js.evaluate("1+2"); rows.add("int $i ${i!!::class.simpleName}")
                        val t = js.evaluate("'abc'"); rows.add("str $t ${t!!::class.simpleName}")
                        val a = js.evaluate("[1,'a',null]") as Array<*>; rows.add("arr ${a.size} ${a[0]!!::class.simpleName} ${a[1]!!::class.simpleName} ${a[2]}")
                        val m = js.evaluate("({k:1})") as Map<*, *>; rows.add("map ${m["k"]} ${m["k"]!!::class.simpleName}")
                        val d = js.evaluate("1.5"); rows.add("dbl $d ${d!!::class.simpleName}")
                        try { js.evaluate("nope") } catch (e: app.cash.quickjs.QuickJsException) { rows.add("err ${e.message}") }
                    }
                } finally { probe.JsHost.engine = null }
            }
        }
        return AnimesPage(rows.map { anime("/g", it, null) }, false)
    }

    private fun popular(page: Int) = AnimesPage(listOf(
        anime("/a/1", "One\tTabbed", "https://animetest.invalid/1.jpg"),
        anime("/a/2", "Two", null),
    ), page < 3)

    override suspend fun getLatestUpdates(page: Int) = AnimesPage(listOf(anime("/a/9", "Latest $page", "https://animetest.invalid/9.jpg")), false)

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
        val rows = ArrayList<String>()
        rows.add("query=$query")
        describe(filters, rows)
        rows.add("pref data_saver=${getSourcePreferences().getBoolean("data_saver", false)}")
        return AnimesPage(rows.map { anime("/s", it, null) }, false)
    }

    override suspend fun getAnimeDetails(anime: SAnime): SAnime =
        if (anime.url == "/a/echo") {
            SAnime.create().apply {
                url = anime.url; title = "Echo: ${anime.title}"; author = "An Author"; artist = ""; status = SAnime.COMPLETED
                genre = "Action"; thumbnail_url = ""; description = ""
            }
        } else {
            SAnime.create().apply {
                url = anime.url; title = "Details of ${anime.url}"; author = "An Author"; artist = ""; status = SAnime.COMPLETED
                genre = "Action, Drama"; thumbnail_url = "https://animetest.invalid/t.jpg"; description = "Line one\nLine two\twith a tab and a back\\slash"
            }
        }

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> =
        if (anime.url == "/a/echo") {
            listOf(SEpisode.create().apply { url = "/e/1"; name = "Title: ${anime.title}"; episode_number = 1f; date_upload = 0L; scanlator = null })
        } else {
            listOf(1, 2, 3, 10).map { n ->
                SEpisode.create().apply { url = "/e/$n"; name = if (n == 2) "Episode 2" else "Ep $n: the title"; episode_number = n.toFloat(); date_upload = if (n == 3) 1700000000000L else 0L; scanlator = if (n == 1) "Group" else null }
            }
        }

    override suspend fun getHosterList(episode: SEpisode): List<Hoster> = when (episode.url) {
        // none marked by the extension: the module marks one by the extension's own "preferred_quality" setting
        "/e/5" -> listOf(Hoster("", Hoster.NO_HOSTER_LIST, listOf(Video("https://cdn.test/5/480.mp4", "480p"), Video("https://cdn.test/5/1080.mp4", "[SUBBED] 1080p"), Video("https://cdn.test/5/720.mp4", "720p"))))
        // none marked and nothing in the setting matches: the extension's own order, first video
        "/e/6" -> listOf(Hoster("", Hoster.NO_HOSTER_LIST, listOf(Video("https://cdn.test/6/a.m3u8", "Auto"), Video("https://cdn.test/6/b.mp4", "Other"))))
        else -> allHosters(episode)
    }

    private fun allHosters(episode: SEpisode): List<Hoster> = listOf(
        Hoster("", Hoster.NO_HOSTER_LIST, listOf(
            Video("https://cdn.test/${episode.url.substringAfterLast('/')}/720.mp4", "720p", 720, null, Headers.headersOf("Referer", "https://animetest.invalid/"), true,
                listOf(Track("https://cdn.test/s.vtt", "en")), listOf(Track("https://cdn.test/a.m4a", "ja"))),
            Video("https://cdn.test/${episode.url.substringAfterLast('/')}/master.m3u8", "Auto"),
        )),
        Hoster("https://hoster.test/embed/${episode.url.substringAfterLast('/')}", "Backup", null, "data \"two\"", true),
        Hoster("https://hoster.test/x", "Needs resolving", listOf(Video("https://animetest.invalid/watch/7", "480p", null, Headers.headersOf("A", "b"))), "", false),
    )

    override suspend fun getVideoList(hoster: Hoster): List<Video> =
        listOf(Video("https://cdn.test/lazy.mp4", "backup:${hoster.hosterUrl}:${hoster.internalData}:${hoster.hosterName}"))

    override suspend fun resolveVideo(video: Video): Video? =
        if (video.videoUrl.isNotEmpty()) video else video.copy(videoUrl = "https://cdn.test/resolved/" + video.videoPageUrl.substringAfterLast('/') + ".mp4", initialized = true)

    override fun popularAnimeRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun popularAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun latestUpdatesParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request = throw UnsupportedOperationException()
    override fun searchAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun animeDetailsParse(response: Response): SAnime = throw UnsupportedOperationException()
    override fun episodeListParse(response: Response): List<SEpisode> = throw UnsupportedOperationException()
}
