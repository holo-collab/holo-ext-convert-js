package ca.mpreg.imagedecoder

import java.io.Closeable
import java.io.InputStream
import java.nio.ByteBuffer

/** HDR image decoder stand-in: fails explicitly so multi-decoder helpers fall back to standard BitmapFactory. */
class ImageDecoder private constructor() : Closeable {
    class Frame(
        val image: ByteBuffer,
        val width: Int,
        val height: Int,
    )

    fun isHdr(): Boolean = false

    fun decodeNext(): Frame? = null

    override fun close() {}

    companion object {
        @Suppress("UNUSED_PARAMETER")
        fun open(stream: InputStream, hdr: Boolean = false): ImageDecoder? {
            throw UnsupportedOperationException("HDR image decoder is not available in a module")
        }
    }
}
