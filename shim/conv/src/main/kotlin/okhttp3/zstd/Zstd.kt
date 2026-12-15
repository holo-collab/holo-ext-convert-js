package okhttp3.zstd

import okhttp3.CompressionInterceptor
import okio.BufferedSource
import okio.Source

/** Probe shim: real Zstd is JNI. The host never offers zstd (it strips it from Accept-Encoding). */
object Zstd : CompressionInterceptor.DecompressionAlgorithm {
    override val encoding: String get() = "zstd"
    override fun decompress(compressedSource: BufferedSource): Source = throw java.io.IOException("zstd not supported in probe")
}
