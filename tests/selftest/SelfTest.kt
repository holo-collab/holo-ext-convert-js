package selftest

import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody

/** A fake extension: its "popular" answer lists the checks. See holoconv/selftest.py. */
class SelfTestSource : HttpSource(), eu.kanade.tachiyomi.source.ConfigurableSource {
    override val name = "selftest"
    override val lang = "en"
    override val id = 1L
    override val baseUrl = "https://selftest.invalid"
    // Keeps only an id, as MangaDot does: the page is /manga/<id>.
    override fun getMangaUrl(manga: eu.kanade.tachiyomi.source.model.SManga): String = "$baseUrl/manga/${manga.url}"
    private var imageUrlCalls = 0

    override val client: okhttp3.OkHttpClient = okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
            val req = chain.request()
            if (req.url.toString() == "https://selftest.invalid/scrambled.png") {
                val b = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
                b.eraseColor(-0x10000)
                val out = java.io.ByteArrayOutputStream()
                b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                b.recycle()
                okhttp3.Response.Builder()
                    .request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(out.toByteArray().toResponseBody("image/png".toMediaTypeOrNull()))
                    .build()
            } else {
                chain.proceed(req)
            }
        }
        .build()

    // The app's loader wants every host import the module could use to be present; a test module that never
    // touches the network would otherwise have none of them (found by this test).
    private fun touchHost() {
        probe.Host.log("selftest")
        probe.Host.sleep(0)
        val prefs = android.app.Application.instance.getSharedPreferences("selftest", 0)
        prefs.edit().putString("k", "v").apply()
        prefs.getString("k", null)
        client.newCall(okhttp3.Request.Builder().url(baseUrl).build()).execute().close()
    }

    override fun getFilterList(): FilterList = contractFilters()

    override fun setupPreferenceScreen(screen: androidx.preference.PreferenceScreen) = contractScreen(screen, getSourcePreferences())

    // Contract test: one title per received filter state, then the values of settings as this code reads them.
    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage {
        val rows = ArrayList<String>()
        rows.add("query=$query")
        describeFilters(filters, rows)
        val p = getSourcePreferences()
        rows.add("pref data_saver=${p.getBoolean("data_saver", false)}")
        rows.add("pref quality=${p.getString("quality", "hi")}")
        rows.add("pref langs=${p.getStringSet("langs", setOf("en"))!!.sorted().joinToString(",")}")
        rows.add("pref nick=${p.getString("nick", "holo")}")
        rows.add("pref locked=${p.getString("locked", "a")}")
        rows.add("pref quality_seen=${p.getString("quality_seen", "-")}")
        return MangasPage(rows.map { r -> SManga.create().apply { url = "/"; title = r } }, false)
    }

    // A deep call chain, to see how the runner reports a stack that runs out (page 2000 + N recurses N * 100 deep).
    private fun deep(n: Int, acc: LongArray): Long = if (n == 0) acc[0] else { val local = LongArray(2); local[0] = acc[0] + n; deep(n - 1, local) + local[1] }

    override suspend fun getPageList(chapter: SChapter): List<Page> = if (chapter.url == "/lazy") {
        listOf(Page(0, "https://selftest.invalid/page0"), Page(1, "https://selftest.invalid/page1"))
    } else {
        super.getPageList(chapter)
    }

    override suspend fun getImageUrl(page: Page): String {
        imageUrlCalls++
        return if (page.url == "https://selftest.invalid/page0") {
            "https://selftest.invalid/scrambled.png"
        } else {
            "https://selftest.invalid/resolved-$imageUrlCalls.png"
        }
    }

    override suspend fun getPopularManga(page: Int): MangasPage {
        if (page == 99) touchHost()
        if (page in 2000..99999) return MangasPage(listOf(SManga.create().apply { url = "/"; title = "deep " + deep((page - 2000) * 100, LongArray(2)) }), false)
        val out = ArrayList<SManga>()
        val sink = { line: String -> out.add(SManga.create().apply { url = "/"; title = line }); Unit }
        // page 1 runs every check; page N+10 runs only check number N (to find which one stops a module)
        runAll(sink, if (page >= 1000) page else if (page >= 10) page - 10 else -1)   // page 1000+N runs the first N checks
        return MangasPage(out, false)
    }
}

class Checks(val sink: (String) -> Unit, val only: Int = -1) {
    var index = 0
    fun check(name: String, body: () -> Unit) {
        val me = index++
        if (only in 0..999 && only != me) return
        if (only >= 1000 && me >= only - 1000) return    // 1000 + N: the first N checks
        if (only == -2) { sink("$me $name"); return }
        try {
            body()
            sink("PASS $name")
        } catch (t: Throwable) {
            sink("FAIL $name: ${t.toString().take(400)}")
        }
    }
}

fun hex(b: ByteArray): String { val sb = StringBuilder(); for (x in b) { sb.append("0123456789abcdef"[(x.toInt() shr 4) and 15]); sb.append("0123456789abcdef"[x.toInt() and 15]) }; return sb.toString() }
fun unhex(s: String): ByteArray { val t = s.replace(" ", ""); return ByteArray(t.length / 2) { ((Character.digit(t[2 * it], 16) shl 4) or Character.digit(t[2 * it + 1], 16)).toByte() } }
fun expect(what: String, want: String, got: String) { if (want != got) throw AssertionError("$what: want $want got $got") }

fun runAll(sink: (String) -> Unit, only: Int = -1) {
    val c = Checks(sink, only)
    cryptoChecks(c)
    otherChecks(c)
    gapChecks(c)
    gapChecks2(c)
    standInChecks(c)
}
