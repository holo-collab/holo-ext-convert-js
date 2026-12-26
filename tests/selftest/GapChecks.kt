package selftest

import android.net.Uri
import android.os.Build
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Method-level gaps found by the first full run: each check names the extension that hit it. */
fun gapChecks(c: Checks) {
    // coolmic, dcuniverseinfinite: Cipher.update / doFinal into an output buffer of the caller's
    val key = SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES")
    val iv = IvParameterSpec(unhex("0f0e0d0c0b0a09080706050403020100"))
    val plain = "hello holo, a message longer than one block".toByteArray()
    fun cbc(mode: Int): Cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").also { it.init(mode, key, iv) }
    val sealed = cbc(Cipher.ENCRYPT_MODE).doFinal(plain)
    c.check("Cipher.doFinal(output, offset) writes the last block into the caller's array") {
        val e = cbc(Cipher.ENCRYPT_MODE)
        val out = ByteArray(5 + sealed.size + 10)
        val n = e.doFinal(plain, 0, plain.size, out, 5)
        expect("count", sealed.size.toString(), n.toString())
        expect("bytes", hex(sealed), hex(out.copyOfRange(5, 5 + n)))
    }
    c.check("Cipher.update(in, off, len, out, outOff) then doFinal(out, outOff)") {
        val d = cbc(Cipher.DECRYPT_MODE)
        val out = ByteArray(sealed.size + 16)
        val n1 = d.update(sealed, 0, sealed.size, out, 0)
        val n2 = d.doFinal(out, n1)
        expect("plain", String(plain), String(out, 0, n1 + n2))
        if (n1 == 0 && n2 == 0) throw AssertionError("nothing written")
    }
    c.check("Cipher.update into a buffer that is too small throws ShortBufferException") {
        val d = cbc(Cipher.DECRYPT_MODE)
        try { d.update(sealed, 0, sealed.size, ByteArray(1), 0); throw AssertionError("no exception") } catch (e: javax.crypto.ShortBufferException) {}
    }
    c.check("Cipher.doFinal(out, outOff) with nothing written before gives the padding block") {
        val e = Cipher.getInstance("AES/CBC/PKCS5Padding").also { it.init(Cipher.ENCRYPT_MODE, key, iv) }
        val out = ByteArray(32)
        val n = e.doFinal(out, 0)
        expect("count", "16", n.toString())
    }
    // dankefurslesen, guya, hachirumi: Build.ID (read for a User-Agent text)
    c.check("android.os.Build.ID is a non-empty text") { if (Build.ID.isNullOrEmpty()) throw AssertionError("empty") }
    // hiveworks: Uri.buildUpon and Uri.Builder; and the readers that other extensions call (getHost, getPath ...)
    c.check("Uri.buildUpon().appendQueryParameter().build()") {
        expect("url", "https://example.com/a/b?x=1&y=a%20b%26c", Uri.parse("https://example.com/a/b").buildUpon().appendQueryParameter("x", "1").appendQueryParameter("y", "a b&c").build().toString())
        expect("keeps query", "https://example.com/a?q=1&r=2", Uri.parse("https://example.com/a?q=1").buildUpon().appendQueryParameter("r", "2").toString())
    }
    c.check("Uri.Builder from nothing: scheme, authority, path segments, query, fragment") {
        val u = Uri.Builder().scheme("https").authority("example.com").appendPath("comic").appendPath("a b").appendEncodedPath("c%2Fd").appendQueryParameter("k", "v").fragment("top").build()
        expect("url", "https://example.com/comic/a%20b/c%2Fd?k=v#top", u.toString())
        expect("clearQuery", "https://example.com/comic/a%20b/c%2Fd#top", u.buildUpon().clearQuery().build().toString())
    }
    c.check("MediaMetadataRetriever answers unknown (null) for every key; kotlin.time.Duration names after the rewrite") {
        val r = android.media.MediaMetadataRetriever()
        r.setDataSource("https://example.invalid/v.mp4", HashMap<String, String>())
        expect("duration", "null", (r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION) ?: "null"))
        r.release()
        expect("duration arithmetic", "2s", (kotlin.time.Duration.parse("5s") - kotlin.time.Duration.parse("3s")).toString())
    }
    c.check("Uri readers: host, path, encodedPath, query, scheme, last segment, parameters") {
        val u = Uri.parse("https://user@www.example.com:8080/a%20b/c.html?x=1&y=a+b&y2=%E3%81%82#frag")
        expect("scheme", "https", u.scheme ?: "")
        expect("host", "www.example.com", u.host ?: "")
        expect("port", "8080", u.port.toString())
        expect("path", "/a b/c.html", u.path ?: "")
        expect("encodedPath", "/a%20b/c.html", u.encodedPath ?: "")
        expect("encodedQuery", "x=1&y=a+b&y2=%E3%81%82", u.encodedQuery ?: "")
        expect("query (decoded, a plus stays a plus)", "x=1&y=a+b&y2=\u3042", u.query ?: "")
        expect("fragment", "frag", u.fragment ?: "")
        expect("last", "c.html", u.lastPathSegment ?: "")
        expect("segments", "a b,c.html", u.pathSegments.joinToString(","))
        expect("param x", "1", u.getQueryParameter("x") ?: "null")
        expect("param y (plus is a space)", "a b", u.getQueryParameter("y") ?: "null")
        expect("param missing", "null", u.getQueryParameter("zz") ?: "null")
        expect("authority", "user@www.example.com:8080", u.authority ?: "")
        expect("relative", "false", u.isRelative.toString())
        val r = Uri.parse("/just/a/path?q=1")
        expect("relative path", "/just/a/path", r.path ?: ""); expect("relative has no host", "null", r.host ?: "null"); expect("relative flag", "true", r.isRelative.toString())
        expect("equals", "true", (Uri.parse("https://a.b/c") == Uri.parse("https://a.b/c")).toString())
    }
    // kickassanime (anime): Uri.fromFile
    c.check("Uri.fromFile gives a file:// address with the path encoded") {
        expect("url", "file:///a/b%20c.txt", Uri.fromFile(java.io.File("/a/b c.txt")).toString())
    }
    // kickassanime, animebalkan (anime): kotlin.Result functions named the dex way (constructor_impl) by D8 and dex2jar: see tests/patcher
    // kensscan: Unicode property classes in a regular expression (the module trapped when it started)
    c.check("regex [^\\p{L}\\p{N}]+ (letters and digits by Unicode property)") {
        expect("replace", "a b 1 \u00e9", Regex("[^\\p{L}\\p{N}]+").replace("a-b 1_\u00e9", " "))
    }
    c.check("regex \\p{L}, \\p{Lu}, \\p{N}, \\p{Alpha} outside and inside brackets") {
        expect("L", "3", Regex("\\p{L}").findAll("ab\u00e9 1").count().toString())
        expect("Lu", "2", Regex("\\p{Lu}").findAll("aBcD").count().toString())
        expect("N", "2", Regex("\\p{N}").findAll("a1b2").count().toString())
        expect("Alpha", "2", Regex("\\p{Alpha}").findAll("a1b").count().toString())
        expect("in brackets", "3", Regex("[\\p{L}\\d]").findAll("a1-\u00e9").count().toString())
        expect("negated Lu", "ab", Regex("\\P{Lu}").findAll("aBb").joinToString("") { it.value })
    }
}

fun gapChecks2(c: Checks) {
    // the same patterns written the ways extensions write them: java String methods, Kotlin Regex, escaped backslash
    c.check("regex \\p{N} through Regex.replace, matches, split and Pattern.compile") {
        expect("replaceAll", "a1b2", "a1!b2?".replace(Regex("[^\\p{L}\\p{N}]"), ""))
        expect("matches", "true", "12\u0663".matches("\\p{N}+".toRegex()).toString())
        expect("compile", "2", java.util.regex.Pattern.compile("\\P{N}").matcher("1a2b3").let { m -> var n = 0; while (m.find()) n++; n }.toString())
        expect("split", "a|b|c", "a1b22c".split(Regex("\\p{N}+")).joinToString("|"))
    }
    c.check("regex: an escaped backslash before p{N} is a literal backslash and p{N}") {
        expect("literal", "true", Regex("\\\\p\\{N\\}").matches("\\p{N}").toString())
    }
    // TeaVM GC compaction + exception handling stress under -O2
    c.check("GC compaction preserves live heap and stack references across exceptions") {
        val kept = ArrayList<Any>()
        var sum = 0
        for (i in 0 until 2500) {
            val s = "item-" + i + "-" + "x".repeat((i % 200) + 16)
            val arr = ByteArray(1024 + (i % 512)) { (i and 0xff).toByte() }
            if (i % 5 == 0) {
                kept.add(s)
                if (kept.size > 400) kept.removeAt(0)
            }
            if (i % 17 == 0) {
                try {
                    throw IllegalStateException(s.substring(0, 10))
                } catch (e: IllegalStateException) {
                    sum += e.message?.length ?: 0
                }
            }
            sum += arr[0].toInt() and 0xff
        }
        if (kept.isEmpty() || !kept.last().toString().startsWith("item-249")) {
            throw AssertionError("lost live object: ${kept.lastOrNull()}")
        }
        if (sum == 0) throw AssertionError("bad sum")
    }
    // TeaVM Object.clone array-element size bug (overflowed byte[]/char[]/short[], truncated long[]/double[])
    c.check("primitive array clone preserves elements without heap smash") {
        val la = longArrayOf(11L, 22L, 33L, 44L, 55L, 66L)
        expect("long", "[11, 22, 33, 44, 55, 66]", la.clone().contentToString())
        val da = doubleArrayOf(1.25, 2.5, 3.75, 4.5, 5.25, 6.5)
        expect("double", "[1.25, 2.5, 3.75, 4.5, 5.25, 6.5]", da.clone().contentToString())
        val ca = charArrayOf('a', 'b', 'c', 'd', 'e', 'f')
        expect("char", "abcdef", String(ca.clone()))
        val sa = shortArrayOf(10, 20, 30, 40, 50)
        expect("short", "[10, 20, 30, 40, 50]", sa.clone().contentToString())
        val keepers = ArrayList<ByteArray>()
        for (i in 0 until 800) {
            val b = ByteArray(16) { (i + it).toByte() }
            val cpy = b.clone()
            val after = ByteArray(24) { 0x5a }
            if (cpy[15] != ((i + 15).toByte()) || after[0] != 0x5a.toByte()) {
                throw AssertionError("corrupt at $i")
            }
            if (i % 4 == 0) keepers.add(after)
        }
        if (keepers.any { it[0] != 0x5a.toByte() }) throw AssertionError("neighbor smashed")
    }
    // LoopDispatcher / ImmediateDispatcher + invokeOnTimeout (withTimeoutOrNull must not start DefaultExecutor)
    c.check("withTimeoutOrNull completes cleanly on the single-thread event loop") {
        val res = probe.runSync { kotlinx.coroutines.withTimeoutOrNull(1000L) { "timed-ok" } }
        expect("timed", "timed-ok", res ?: "null")
        val compatIo = probe.runSync {
            kotlinx.coroutines.withContext(probe.Compat.ioDispatcher()) {
                kotlinx.coroutines.withTimeoutOrNull(1000L) { "io-timed-ok" }
            }
        }
        expect("io compat timed", "io-timed-ok", compatIo ?: "null")
        if (System.getProperty("probe.jvm") == null) {
            val ioRes = probe.runSync {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(1000L) { "io-timed-ok" }
                }
            }
            expect("io timed", "io-timed-ok", ioRes ?: "null")
            val defRes = probe.runSync {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    kotlinx.coroutines.withTimeoutOrNull(1000L) { "def-timed-ok" }
                }
            }
            expect("default timed", "def-timed-ok", defRes ?: "null")
        }
    }
    // Embedded APK assets via ClassLoader.getResourceAsStream and Class.getResource
    c.check("embedded assets are readable through getResourceAsStream and Class.getResource") {
        val cl = SelfTestSource::class.java.classLoader
        cl.getResourceAsStream("assets/selftest.properties")!!.use { ins ->
            expect("bundle", "hello-asset", java.util.PropertyResourceBundle(ins).getString("greeting"))
        }
        val url = SelfTestSource::class.java.getResource("/assets/selftest.properties")
            ?: throw AssertionError("missing resource URL")
        val text = url.openStream().use { it.readBytes().toString(Charsets.UTF_8).trim() }
        expect("url", "greeting=hello-asset", text)
    }
    // Linear-time regex (RE2J with java.util.regex fallback) for long escaped JSON strings and lookahead
    c.check("regex handles long escaped JSON strings without stack overflow plus lookahead fallback") {
        val len = if (System.getProperty("probe.jvm") == null) 400 else 60
        val payload = buildString {
            append("init(obj: JSON.parse('")
            repeat(len) { append("""{"k":\u0022v$it\u0022},""") }
            append("""done"}')""")
        }
        val rx = Regex("""([a-zA-Z0-9_]+):\s*JSON\.parse\('((?:[^'\\]|\\.)*)'\)""")
        val m = rx.find(payload) ?: throw AssertionError("no match")
        expect("key", "obj", m.groupValues[1])
        if (!m.groupValues[2].endsWith("""done"}""")) throw AssertionError("bad group 2")
        // Negative lookahead falls back to java.util.regex cleanly
        val la = Regex("""\\(?![\"\\/bfnrt]|u[0-9a-fA-F]{4})""")
        expect("lookahead", "ok_x", la.replace("""ok\x""", "_"))
        // Kotlin matchAt uses Matcher.region / useTransparentBounds / useAnchoringBounds
        val ma = Regex("[a-z]+").matchAt("123abc456", 3) ?: throw AssertionError("no matchAt")
        expect("matchAt", "abc", ma.value)
        val pa = java.util.regex.Pattern.compile("\\p{N}+")
        expect("split", "a|b", pa.split("a12b").joinToString("|"))
        expect("replaceAll", "X-X", pa.matcher("12-34").replaceAll("X"))
    }
    // Jsoup.connect: jsoup's own downloader needs Java networking a module lacks; the page is asked of the module's client
    c.check("Jsoup.connect builds its request for the module's network client") {
        val conn = org.jsoup.Jsoup.connect("https://jsoup.invalid/list?x=1")
            .userAgent("UA").referrer("https://ref.invalid/").header("X-Test", "y")
            .cookie("a", "1").cookie("b", "2").data("q", "one two")
        if (conn !is probe.HostJsoupConnection) throw AssertionError("not the module's stand-in")
        val req = conn.buildRequest()
        expect("get method", "GET", req.method)
        expect("get url", "https://jsoup.invalid/list?x=1&q=one%20two", req.url.toString())
        expect("user agent", "UA", req.header("User-Agent") ?: "null")
        expect("referer", "https://ref.invalid/", req.header("Referer") ?: "null")
        expect("header", "y", req.header("X-Test") ?: "null")
        expect("cookies", "a=1; b=2", req.header("Cookie") ?: "null")
        val post = org.jsoup.Jsoup.connect("https://jsoup.invalid/send").data("k", "v w").method(org.jsoup.Connection.Method.POST)
        val preq = (post as probe.HostJsoupConnection).buildRequest()
        expect("post method", "POST", preq.method)
        val buf = okio.Buffer(); preq.body!!.writeTo(buf)
        expect("post body", "k=v+w", buf.readUtf8())
        val raw = org.jsoup.Jsoup.connect("https://jsoup.invalid/json").requestBody("{\"a\":1}").header("Content-Type", "application/json").method(org.jsoup.Connection.Method.POST)
        val rreq = (raw as probe.HostJsoupConnection).buildRequest()
        val rbuf = okio.Buffer(); rreq.body!!.writeTo(rbuf)
        expect("raw body", "{\"a\":1}", rbuf.readUtf8())
        expect("raw type", "application/json", rreq.body!!.contentType()?.toString()?.substringBefore(';') ?: "null")
    }
    // P-256 keys and SHA256withECDSA (MadaraDex signs its requests): made and checked in the module itself
    c.check("EC P-256 key pairs and SHA256withECDSA signatures") {
        val hex = { b: ByteArray -> b.joinToString("") { "%02x".format(it.toInt() and 0xff) } }
        // The public key of private key 7, as the JDK derives it (it accepts the JDK's signatures made with key 7).
        expect("fixed point", "3059301306072a8648ce3d020106082a8648ce3d030107034200048e533b6fa0bf7b4625bb30667c01fb607ef9f8b8a80fef5b300628703187b2a373eb1dbde03318366d069f83a6f5900053c73633cb041b21c55e1a86c1f400b4",
            hex(probe.holo.ec.P256.publicKeyX509(probe.holo.ec.P256.publicPoint(java.math.BigInteger.valueOf(7)))))
        val g = java.security.KeyPairGenerator.getInstance("EC")
        g.initialize(java.security.spec.ECGenParameterSpec("secp256r1"))
        val kp = g.generateKeyPair()
        expect("public format", "X.509", kp.public.format)
        expect("public length", "91", kp.public.encoded.size.toString())
        if (System.getProperty("probe.jvm") == null) {
            val msg = "sign me".toByteArray()
            val s = java.security.Signature.getInstance("SHA256withECDSA")
            s.initSign(kp.private); s.update(msg)
            val sig = s.sign()
            val v = java.security.Signature.getInstance("SHA256withECDSA")
            v.initVerify(kp.public); v.update(msg)
            expect("verifies", "true", v.verify(sig).toString())
            v.initVerify(kp.public); v.update("other".toByteArray())
            expect("other data", "false", v.verify(sig).toString())
        }
        val other = java.security.KeyPairGenerator.getInstance("EC")
        other.initialize(java.security.spec.ECGenParameterSpec("secp384r1"))
        try { other.generateKeyPair(); throw AssertionError("secp384r1 should be refused") } catch (e: IllegalStateException) {
            expect("refusal", "key pair generation (EC secp384r1) is not available in a module", e.message ?: "null")
        }
    }
    // Native Rust HTML5 DOM + Jsoup CSS selector parity + native JS RegExp parity (tested on both JVM and QuickJS)
    c.check("Native Jsoup HTML5 parsing, CSS selectors, traversal, absUrl, and mutations") {
        val html = """<!doctype html>
            <html><head><title>  Test   Title </title></head>
            <body>
              <div id="list" data-count="3">
                <div class="row active" data-num="10"><a href="/ch/10"><span>Ch. 10</span></a><time datetime="2025-01-02">Jan 2</time></div>
                <div class="row" data-num="9"><a href="/ch/9"><span>Ch. 9</span></a><time datetime="2025-01-01">Jan 1</time></div>
                <div class="row extra" data-num="8"><a href="/ch/8"><span>Bonus Story</span></a></div>
              </div>
              <noscript><img data-src="/covers/1.webp"></noscript>
              <script>var secret = "a < b & c";</script>
              <p>Hello&nbsp;world   again</p>
            </body></html>"""
        val doc = org.jsoup.Jsoup.parse(html, "https://site.invalid/series/1/")
        expect("title", "Test Title", doc.title())
        expect("location", "https://site.invalid/series/1/", doc.location())
        val rows = doc.select("#list > div.row")
        expect("rows", "3", rows.size.toString())
        expect("first abs:href", "https://site.invalid/ch/10", rows.first()!!.selectFirst("> a")!!.attr("abs:href"))
        expect("parent id", "list", rows[1].parent()!!.id())
        expect("next sib num", "8", rows[1].nextElementSibling()!!.attr("data-num"))
        expect("prev sib num", "10", rows[1].previousElementSibling()!!.attr("data-num"))
        expect("contains", "1", doc.select("div.row:contains(bonus)").size.toString())
        expect("has", "2", doc.select("div.row:has(> time[datetime])").size.toString())
        expect("not", "2", doc.select("div.row:not(.extra)").size.toString())
        expect("attr regex", "1", doc.select("div[data-num~=^\\d{2}$]").size.toString())
        expect("attr prefix", "4", doc.select("div[^data-]").size.toString())
        expect("eq", "9", doc.selectFirst("div.row:eq(1)")!!.attr("data-num"))
        expect("nth odd", "2", doc.select("div.row:nth-child(odd)").size.toString())
        expect("noscript img", "https://site.invalid/covers/1.webp", doc.selectFirst("noscript > img")!!.absUrl("data-src"))
        expect("script data", """var secret = "a < b & c";""", doc.selectFirst("script")!!.data())
        expect("script text empty", "", doc.selectFirst("script")!!.text())
        expect("nbsp text", "Hello world again", doc.selectFirst("p")!!.text())
        // InputStream parse + parseBodyFragment + unescapeEntities
        val fromStream = org.jsoup.Jsoup.parse(java.io.ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)), null, "https://site.invalid/s/")
        expect("stream rows", "3", fromStream.select("div.row").size.toString())
        val frag = org.jsoup.Jsoup.parseBodyFragment("""<a href="/f">Frag</a>""", "https://site.invalid/x/")
        expect("frag url", "https://site.invalid/f", frag.body().selectFirst("a")!!.absUrl("href"))
        expect("unescape", "A & B <3", org.jsoup.parser.Parser.unescapeEntities("A &amp; B &lt;3", false))
        // Mutations: remove + attr set
        doc.select("div.extra").remove()
        expect("after remove", "2", doc.select("div.row").size.toString())
        rows[0].attr("data-num", "99")
        expect("after attr set", "99", doc.selectFirst("div.row")!!.attr("data-num"))
    }
    c.check("Native JS RegExp matches, groups, inline flags, replaceAll, and split parity") {
        val p = java.util.regex.Pattern.compile("(?i)chapter\\s+(\\d+(?:\\.\\d+)?)")
        val m = p.matcher("Read CHAPTER  12.5 now and chapter 13")
        if (!m.find()) throw AssertionError("find 1")
        expect("g0", "CHAPTER  12.5", m.group(0))
        expect("g1", "12.5", m.group(1))
        expect("start0", "5", m.start().toString())
        expect("end0", "18", m.end().toString())
        expect("start1", "14", m.start(1).toString())
        expect("end1", "18", m.end(1).toString())
        if (!m.find()) throw AssertionError("find 2")
        expect("g1_2", "13", m.group(1))
        if (m.find()) throw AssertionError("unexpected find 3")
        expect("matches", "true", java.util.regex.Pattern.compile("\\d+").matcher("12345").matches().toString())
        expect("matches false", "false", java.util.regex.Pattern.compile("\\d+").matcher("123a").matches().toString())
        expect("lookingAt", "true", java.util.regex.Pattern.compile("\\d+").matcher("123a").lookingAt().toString())
        expect("replaceAll refs", "[a=1] [b=2]", java.util.regex.Pattern.compile("(\\w+):(\\d+)").matcher("a:1 b:2").replaceAll("[$1=$2]"))
        expect("replaceAll dollar", "\$x", java.util.regex.Pattern.compile("y").matcher("y").replaceAll("\\\$x"))
        expect("replaceFirst", "X-2-3", java.util.regex.Pattern.compile("\\d").matcher("1-2-3").replaceFirst("X"))
        expect("split", "a|b|c", java.util.regex.Pattern.compile("[,;\\s]+").split("a, b;c  ").joinToString("|"))
    }
}
