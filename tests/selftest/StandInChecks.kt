package selftest

private object StandInMarker

/** Checks for the Android UI, graphics/canvas/text, security/crypto, DexClassLoader, and OkHttp stand-ins. */
fun standInChecks(c: Checks) {
    c.check("Activity, Resources, Dialog, Window, FrameLayout, WebView and WebSettings stand-ins") {
        val act = android.app.Activity()
        if (act.isDestroyed || act.isFinishing) throw AssertionError("activity state")
        val sysRes = android.content.res.Resources.getSystem()
        val res = android.app.Application.instance.resources
        expect("uiMode", "0", res.configuration.uiMode.toString())
        val dm = res.displayMetrics
        if (dm.widthPixels < 0 || dm.heightPixels < 0 || sysRes == null) throw AssertionError("metrics")

        val spec = android.view.View.MeasureSpec.makeMeasureSpec(100, android.view.View.MeasureSpec.EXACTLY)
        if ((spec and android.view.View.MeasureSpec.EXACTLY) == 0) throw AssertionError("measureSpec")
        val fl = android.widget.FrameLayout(android.app.Application.instance)
        val wv = android.webkit.WebView(android.app.Application.instance)
        fl.addView(wv, android.widget.FrameLayout.LayoutParams(10, 20, 1))
        fl.removeView(wv)
        wv.measure(spec, spec)
        wv.layout(0, 0, 10, 20)
        wv.layoutParams = android.view.ViewGroup.LayoutParams(10, 20)
        wv.setBackgroundColor(0)
        wv.importantForAccessibility = 2
        wv.translationX = 1f
        wv.translationY = 2f
        if (wv.width < 0 || wv.height < 0) throw AssertionError("view size")

        val dlg = android.app.Dialog(android.app.Application.instance, 0)
        dlg.setContentView(fl)
        val win = dlg.window!!
        win.addFlags(1)
        win.clearFlags(1)
        win.setDimAmount(0.5f)
        win.setLayout(100, 200)
        win.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        val attrs = win.attributes
        attrs.alpha = 0f
        win.attributes = attrs
        dlg.setOnCancelListener {}
        dlg.setOnDismissListener {}
        dlg.show()
        if (!dlg.isShowing) throw AssertionError("dialog not showing")
        dlg.dismiss()
        if (dlg.isShowing) throw AssertionError("dialog still showing")
        if (dlg.context == null) throw AssertionError("dialog context null")

        android.webkit.WebView.getWebViewClassLoader()
        val ws = wv.settings
        ws.domStorageEnabled = true
        if (!ws.domStorageEnabled) throw AssertionError("domStorage")
        ws.loadWithOverviewMode = true
        if (!ws.loadWithOverviewMode) throw AssertionError("overview")
        ws.useWideViewPort = true
        if (!ws.useWideViewPort) throw AssertionError("wideViewPort")
        ws.mixedContentMode = 2
        expect("mixedContent", "2", ws.mixedContentMode.toString())
        ws.blockNetworkImage = true
        if (!ws.blockNetworkImage) throw AssertionError("blockNetImg")
        wv.setWebChromeClient(object : android.webkit.WebChromeClient() {})
        val msg = android.webkit.ConsoleMessage("hi", "src", 7, android.webkit.ConsoleMessage.MessageLevel.WARNING)
        expect("console", "WARNING:7:hi@src", "${msg.messageLevel().name}:${msg.lineNumber()}:${msg.message()}@${msg.sourceId()}")
        val detail = android.webkit.RenderProcessGoneDetail()
        if (detail.didCrash()) throw AssertionError("didCrash")
    }

    c.check("Bitmap pixel backing, Canvas rect blitting, Point, Rect and text layout stand-ins") {
        val pt = android.graphics.Point(3, 4)
        expect("pt", "3,4", "${pt.x},${pt.y}")
        val r = android.graphics.Rect()
        r.set(1, 2, 11, 22)
        expect("rect", "10x20 false 6.0,12.0", "${r.width()}x${r.height()} ${r.isEmpty} ${r.exactCenterX()},${r.exactCenterY()}")
        val rf = android.graphics.RectF(0f, 0f, 5f, 6f)
        expect("rectF", "5.0x6.0", "${rf.width()}x${rf.height()}")

        val src = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        src.eraseColor(0x11223344)
        src.setPixels(IntArray(4) { 0x55667788 }, 0, 2, 1, 1, 2, 2)
        val dst = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        dst.eraseColor(0)
        val canvas = android.graphics.Canvas(dst)
        val s = canvas.save()
        canvas.translate(1f, 1f)
        canvas.drawBitmap(src, android.graphics.Rect(1, 1, 3, 3), android.graphics.Rect(0, 0, 2, 2), android.graphics.Paint())
        canvas.restore()
        expect("save", s.toString(), canvas.save().toString())

        val got = IntArray(4)
        dst.getPixels(got, 0, 2, 1, 1, 2, 2)
        expect("blit", "55667788", Integer.toHexString(got[0]))
        val crop = android.graphics.Bitmap.createBitmap(dst, 1, 1, 2, 2)
        expect("crop", "2x2", "${crop.width}x${crop.height}")
        val copied = crop.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
        val one = IntArray(1)
        copied.getPixels(one, 0, 1, 0, 0, 1, 1)
        expect("copy", "55667788", Integer.toHexString(one[0]))
        val bad = android.graphics.BitmapFactory.decodeStream(java.io.ByteArrayInputStream(byteArrayOf(1, 2)))
        if (bad != null) throw AssertionError("bad decodeStream should be null")

        val tileSrc = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        for (y in 0 until 4) for (x in 0 until 4) {
            tileSrc.setPixels(intArrayOf(if (x < 2) -0x10000 else -0xffff01), 0, 1, x, y, 1, 1)
        }
        val unscrambled = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        val uCanvas = android.graphics.Canvas(unscrambled)
        uCanvas.drawBitmap(tileSrc, android.graphics.Rect(0, 0, 2, 4), android.graphics.Rect(2, 0, 4, 4), null)
        uCanvas.drawBitmap(tileSrc, android.graphics.Rect(2, 0, 4, 4), android.graphics.Rect(0, 0, 2, 4), null)

        val pngOut = java.io.ByteArrayOutputStream()
        if (!unscrambled.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, pngOut)) throw AssertionError("png compress")
        val pngBytes = pngOut.toByteArray()
        if (pngBytes.size < 8 || (pngBytes[0].toInt() and 0xff) != 0x89 || pngBytes[1] != 'P'.code.toByte()) {
            throw AssertionError("not png magic")
        }
        val decArr = android.graphics.BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
            ?: throw AssertionError("decodeByteArray png")
        expect("decArrSize", "4x4", "${decArr.width}x${decArr.height}")
        val decStream = android.graphics.BitmapFactory.decodeStream(java.io.ByteArrayInputStream(pngBytes))
            ?: throw AssertionError("decodeStream png")
        val pxLeft = IntArray(1)
        val pxRight = IntArray(1)
        decStream.getPixels(pxLeft, 0, 1, 0, 0, 1, 1)
        decStream.getPixels(pxRight, 0, 1, 2, 0, 1, 1)
        expect("swapLeft", Integer.toHexString(-0xffff01), Integer.toHexString(pxLeft[0]))
        expect("swapRight", Integer.toHexString(-0x10000), Integer.toHexString(pxRight[0]))

        val jpgOut = java.io.ByteArrayOutputStream()
        if (!unscrambled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, jpgOut)) throw AssertionError("jpeg compress")
        val jpgBytes = jpgOut.toByteArray()
        if (jpgBytes.size < 2 || (jpgBytes[0].toInt() and 0xff) != 0xff || (jpgBytes[1].toInt() and 0xff) != 0xd8) {
            throw AssertionError("not jpeg magic")
        }
        val decJpg = android.graphics.BitmapFactory.decodeByteArray(jpgBytes, 0, jpgBytes.size)
            ?: throw AssertionError("decodeByteArray jpg")
        expect("decJpgSize", "4x4", "${decJpg.width}x${decJpg.height}")
        tileSrc.recycle()
        unscrambled.recycle()
        decArr.recycle()
        decStream.recycle()
        decJpg.recycle()

        // Many unscrambling interceptors recycle the source tile sheet before compressing the output canvas.
        val s2 = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        s2.eraseColor(-0xff0100)
        val d2 = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(d2).drawBitmap(s2, 0f, 0f, null)
        s2.recycle()
        val earlyOut = java.io.ByteArrayOutputStream()
        if (!d2.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, earlyOut)) throw AssertionError("early recycle compress")
        val earlyDec = android.graphics.BitmapFactory.decodeByteArray(earlyOut.toByteArray(), 0, earlyOut.size())
            ?: throw AssertionError("early recycle decode")
        val earlyPx = IntArray(1)
        earlyDec.getPixels(earlyPx, 0, 1, 0, 0, 1, 1)
        expect("earlyRecycle", Integer.toHexString(-0xff0100), Integer.toHexString(earlyPx[0]))
        d2.recycle()
        earlyDec.recycle()

        src.recycle()
        dst.recycle()

        val tp = android.text.TextPaint().apply {
            color = -16777216
            textSize = 24f
            isAntiAlias = true
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val span = object : android.text.style.MetricAffectingSpan() {
            override fun updateMeasureState(p: android.text.TextPaint) {}
            override fun updateDrawState(tp2: android.text.TextPaint) {}
        }
        val ss = android.text.SpannableString("hello world")
        ss.setSpan(span, 0, 5, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val layout = android.text.StaticLayout(ss, tp, 200, android.text.Layout.Alignment.ALIGN_NORMAL, 1.0f, 0f, true)
        if (layout.height <= 0) throw AssertionError("layout height")
        layout.draw(canvas)
    }

    c.check("DexClassLoader, Signature/OAEP crypto stand-ins and OkHttp certificatePinner/newWebSocket") {
        try {
            dalvik.system.DexClassLoader("a.dex", "opt", null, StandInMarker::class.java.classLoader)
            throw AssertionError("DexClassLoader should fail")
        } catch (_: UnsupportedOperationException) {}

        val sig = java.security.Signature.getInstance("SHA256withECDSA")
        try {
            sig.update(byteArrayOf(1, 2, 3))
            sig.sign()
            throw AssertionError("sign without init should fail")
        } catch (_: java.security.GeneralSecurityException) {}

        val oaep = javax.crypto.spec.OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            java.security.spec.MGF1ParameterSpec.SHA256,
            javax.crypto.spec.PSource.PSpecified.DEFAULT
        )
        expect("oaep", "SHA-256", oaep.digestAlgorithm)

        val pinner = okhttp3.CertificatePinner.Builder()
            .add("example.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
            .build()
        val client = okhttp3.OkHttpClient.Builder().certificatePinner(pinner).build()
        if (client.certificatePinner() !== pinner) throw AssertionError("certificatePinner mismatch")
        try {
            client.newWebSocket(
                okhttp3.Request.Builder().url("https://example.com").build(),
                object : okhttp3.WebSocketListener() {}
            )
            throw AssertionError("newWebSocket should fail")
        } catch (_: java.io.IOException) {}

        val thumb = eu.kanade.tachiyomi.source.model.SChapter.Thumbnail("https://example.test/thumb.jpg", 1.5)
        expect("thumbUrl", "https://example.test/thumb.jpg", thumb.url)
        expect("thumbAspect", "1.5", thumb.aspectRatio.toString())
        val ch1 = eu.kanade.tachiyomi.source.model.SChapter.create().apply {
            url = "/c/1"
            name = "Chapter 1"
            thumbnail = thumb
        }
        val ch2 = eu.kanade.tachiyomi.source.model.SChapter.create()
        ch2.copyFrom(ch1)
        expect("chThumbUrl", "https://example.test/thumb.jpg", ch2.thumbnail?.url ?: "")
        expect("chThumbAspect", "1.5", ch2.thumbnail?.aspectRatio.toString())
    }

    c.check("Color, StaticLayout, QuickJs, SequenceInputStream, MessageDigest subclass, Charsets, UUID and ImageDecoder stand-ins") {
        expect("colorRgb", "ff010203", Integer.toHexString(android.graphics.Color.rgb(1, 2, 3)))
        expect("colorHex", "ff112233", Integer.toHexString(android.graphics.Color.parseColor("#ff112233")))

        val slTp = android.text.TextPaint().apply { textSize = 24f }
        val sl = android.text.StaticLayout.Builder.obtain("hello world", 0, 11, slTp, 200)
            .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()
        if (sl.lineCount < 1) throw AssertionError("StaticLayout.Builder lineCount=${sl.lineCount}")

        val qjs = app.cash.quickjs.QuickJs.create()
        val compiled = qjs.compile("1 + 2", "test.js")
        expect("quickjsExec", "3", qjs.execute(compiled).toString())
        qjs.close()

        val seq = java.io.SequenceInputStream(
            java.io.ByteArrayInputStream(byteArrayOf(1, 2)),
            java.io.ByteArrayInputStream(byteArrayOf(3, 4))
        )
        expect("seqBytes", "1,2,3,4", seq.readBytes().joinToString(","))

        val mdSub = object : java.security.MessageDigest("TEST") {
            override fun engineGetDigestLength() = 2
            override fun engineUpdate(input: Byte) {}
            override fun engineUpdate(input: ByteArray, offset: Int, len: Int) {}
            override fun engineDigest() = byteArrayOf(7, 8)
            override fun engineReset() {}
        }
        expect("mdSub", "7,8", mdSub.digest().joinToString(","))

        expect("gbk", "UTF-8", java.nio.charset.Charset.forName("GBK").name())
        expect("ms932", "UTF-8", java.nio.charset.Charset.forName("MS932").name())

        val u1 = java.util.UUID.fromString("01234567-89ab-cdef-0123-456789abcdef")
        val u2 = java.util.UUID.fromString("01234567-89ab-cdef-0123-456789abcdf0")
        expect("uuidMsb", "0x123456789abcdef", "0x" + java.lang.Long.toHexString(u1.mostSignificantBits))
        expect("uuidLsb", "0x123456789abcdef", "0x" + java.lang.Long.toHexString(u1.leastSignificantBits))
        if (u1.compareTo(u2) >= 0) throw AssertionError("uuid compareTo")

        expect("wvPkg", "131.0.0.0", android.webkit.WebView.getCurrentWebViewPackage()!!.versionName ?: "")
        val ad = android.app.AlertDialog.Builder(android.app.Application.instance).setTitle("t").show()
        if (!ad.isShowing) throw AssertionError("AlertDialog not showing")
        ad.dismiss()

        val pngBytes = unscrambledBytesForDecoder()
        val dec = tachiyomi.decoder.ImageDecoder.newInstance(java.io.ByteArrayInputStream(pngBytes))
            ?: throw AssertionError("tachiyomi decoder null")
        val decBmp = dec.decode(null, 1) ?: throw AssertionError("tachiyomi decode null")
        expect("tdec", "2x2", "${decBmp.width}x${decBmp.height}")
        decBmp.recycle()
        dec.recycle()

        val uCtor = java.util.UUID(0x0123456789abcdefL, -0x123456789abcdefL)
        expect("uuidCtorMsb", "123456789abcdef", java.lang.Long.toHexString(uCtor.mostSignificantBits))
        expect("uuidCtorLsb", "fedcba9876543211", java.lang.Long.toHexString(uCtor.leastSignificantBits))

        val lp = android.widget.FrameLayout.LayoutParams(10, 20)
        lp.setMarginEnd(8)
        expect("marginEnd", "8", lp.marginEnd.toString())

        val dm2 = android.util.DisplayMetrics()
        expect("densityDpi", "160", dm2.densityDpi.toString())

        val intent = android.content.Intent()
            .setComponent(android.content.ComponentName("a", "b"))
            .addFlags(1)
            .putExtra("k", 42L)
        expect("intentComp", "a/b", "${intent.component?.packageName}/${intent.component?.className}")

        android.icu.text.RuleBasedCollator().apply {
            setNumericCollation(true)
            freeze()
        }

        if (android.provider.Settings.Global.getString(android.content.ContentResolver(), "device_name") != null) {
            throw AssertionError("Settings.Global.getString")
        }
        val codecs = android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS)
        expect("codecsLen", "0", codecs.codecInfos.size.toString())

        val sched = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
        var ranNow = 0
        val nowF = sched.schedule({ ranNow += 1 }, 0L, java.util.concurrent.TimeUnit.MILLISECONDS)
        nowF.get()
        expect("schedNow", "1", ranNow.toString())
        val perF = sched.scheduleWithFixedDelay({ ranNow += 10 }, 1000L, 1000L, java.util.concurrent.TimeUnit.MILLISECONDS)
        if (perF.isDone || !perF.cancel(false) || !perF.isCancelled) throw AssertionError("scheduled periodic handle")
        sched.shutdown()

        val dis = java.security.DigestInputStream(
            java.io.ByteArrayInputStream(byteArrayOf(1, 2, 3)),
            java.security.MessageDigest.getInstance("SHA-256"),
        )
        val buf = ByteArray(3)
        expect("disRead", "3", dis.read(buf).toString())
        expect("disDigestLen", "32", dis.messageDigest.digest().size.toString())
    }
}

private fun unscrambledBytesForDecoder(): ByteArray {
    val bmp = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.eraseColor(-0x10000)
    val out = java.io.ByteArrayOutputStream()
    if (!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) throw AssertionError("png")
    bmp.recycle()
    return out.toByteArray()
}
