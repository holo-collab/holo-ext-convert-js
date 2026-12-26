package probe

/** Kotlin face of the host imports (HostNative). Encodings are plain text lines + raw body. */
object Host {
    /** Reference runs on a normal JVM (-Dprobe.jvm=1) use a plain-Java host loaded by name, so
     *  TeaVM never compiles it into the module. */
    interface Impl {
        fun http(req: ByteArray): ByteArray?
        fun img(req: ByteArray): ByteArray?
        fun nowMillis(): Long
        fun sleep(ms: Long)
    }
    private val jvm: Impl? = if (System.getProperty("probe.jvm") != null) Class.forName("probe.JvmHost").getDeclaredConstructor().newInstance() as Impl else null
    private var jvmPending: ByteArray = ByteArray(0)
    private val jvmPrefs = HashMap<String, String>()

    class RawResponse(
        val status: Int,
        val reason: String,
        val headers: List<Pair<String, String>>,
        val rawBuf: ByteArray,
        val bodyOffset: Int,
        val bodyLen: Int,
        val sentAt: Long,
        val receivedAt: Long,
    ) {
        val body: ByteArray get() = if (bodyOffset == 0 && bodyLen == rawBuf.size) rawBuf else rawBuf.copyOfRange(bodyOffset, bodyOffset + bodyLen)
    }

    private val USE_NATIVE_UTF8 = HostNative.hasUtf8()

    @JvmStatic
    fun utf8(buf: ByteArray, off: Int, len: Int): String {
        if (len <= 0) return ""
        if (USE_NATIVE_UTF8) {
            val s = HostNative.utf8Decode(buf, off, len)
            if (s != null) return s
        }
        return String(buf, off, len, Charsets.UTF_8)
    }

    /** Time spent inside host HTTP calls, so the caller can split network from interpreter time. */
    @JvmStatic var httpMillis: Long = 0
    @JvmStatic var httpCalls: Int = 0
    /** True during zero-network image interceptor dry-run probing. */
    @JvmStatic var dryRunIntercept: Boolean = false
    class DryRunNeedsNetwork : RuntimeException("dry-run requires network")

    private fun take(len: Int): ByteArray {
        val out = ByteArray(len)
        if (len > 0) HostNative.take(out, len)
        return out
    }

    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8)

    @JvmStatic
    fun http(method: String, url: String, headers: List<Pair<String, String>>, body: ByteArray?): RawResponse? {
        if (dryRunIntercept) throw DryRunNeedsNetwork()
        val sb = StringBuilder()
        sb.append(method).append('\n').append(url).append('\n').append(headers.size).append('\n')
        for ((k, v) in headers) sb.append(k).append('\n').append(v).append('\n')
        sb.append(body?.size ?: 0).append('\n')
        val headStr = sb.toString()
        val t0 = nowMillis()
        val resp: ByteArray
        if (jvm != null) {
            val head = bytes(headStr)
            val req = if (body == null || body.isEmpty()) head else head + body
            resp = jvm.http(req) ?: return null
            httpMillis += nowMillis() - t0
            httpCalls++
        } else {
            val len = if (body == null || body.isEmpty()) {
                HostNative.httpStr(headStr)
            } else {
                val head = bytes(headStr)
                val req = head + body
                HostNative.http(req, req.size)
            }
            httpMillis += nowMillis() - t0
            httpCalls++
            if (len < 0) return null
            resp = take(len)
        }
        // status \n reason \n sent \n received \n n \n (name \n value \n)* body
        var pos = 0
        fun line(): String {
            var end = pos
            while (resp[end] != '\n'.code.toByte()) end++
            val s = utf8(resp, pos, end - pos)
            pos = end + 1
            return s
        }
        val status = line().toInt()
        val reason = line()
        val sent = line().toLong()
        val received = line().toLong()
        val n = line().toInt()
        val hs = ArrayList<Pair<String, String>>(n)
        repeat(n) { hs += line() to line() }
        return RawResponse(status, reason, hs, resp, pos, resp.size - pos, sent, received)
    }

    @JvmStatic
    fun prefGet(key: String): String? {
        if (jvm != null) return jvmPrefs[key]
        val k = bytes(key)
        val len = HostNative.prefGet(k, k.size)
        return if (len < 0) null else String(take(len), Charsets.UTF_8)
    }

    @JvmStatic
    fun prefSet(key: String, value: String?) {
        if (jvm != null) { if (value == null) jvmPrefs.remove(key) else jvmPrefs[key] = value; return }
        val k = bytes(key)
        val v = value?.let { bytes(it) } ?: ByteArray(0)
        HostNative.prefSet(k, k.size, v, if (value == null) -1 else v.size)
    }

    @JvmStatic
    fun log(msg: String) {
        if (jvm != null) { System.err.println(msg); return }
        val b = bytes(msg)
        HostNative.log(b, b.size)
    }

    /** Random bytes from the host (WASI random_get). Reference runs on a JVM use java.util.Random, which is fine
     *  for checks. */
    @JvmStatic
    fun randomBytes(out: ByteArray) {
        if (jvm != null) { java.util.Random().nextBytes(out); return }
        if (HostNative.random(out, out.size) != 0) throw IllegalStateException("host gave no random bytes")
    }

    @JvmStatic
    fun nowMillis(): Long = jvm?.nowMillis() ?: HostNative.nowMs()

    @JvmStatic
    fun sleep(ms: Long) {
        if (dryRunIntercept) return
        if (jvm != null) jvm.sleep(ms) else HostNative.sleepMs(ms.toInt())
    }

    @JvmStatic
    fun nextCommand(): String? {
        val len = HostNative.nextCmd()
        return if (len < 0) null else String(take(len), Charsets.UTF_8)
    }

    @JvmStatic
    fun img(req: ByteArray): ByteArray {
        if (dryRunIntercept) throw DryRunNeedsNetwork()
        val resp = if (jvm != null) {
            jvm.img(req) ?: throw IllegalStateException("image host call failed")
        } else {
            val len = HostNative.img(req, req.size)
            if (len <= 0) throw IllegalStateException("image host call failed")
            take(len)
        }
        if (resp[0] != 1.toByte()) {
            throw IllegalStateException(String(resp, 1, resp.size - 1, Charsets.UTF_8))
        }
        return resp.copyOfRange(1, resp.size)
    }

    @JvmStatic
    fun result(text: String) {
        HostNative.resultStr(text)
    }

    @JvmStatic
    fun resultBytes(data: ByteArray) {
        HostNative.result(data, data.size)
    }
}
