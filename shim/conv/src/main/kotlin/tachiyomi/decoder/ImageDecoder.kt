package tachiyomi.decoder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import java.io.InputStream

/** Host-backed ImageDecoder stand-in wrapping decoded ARGB Bitmap handles. */
class ImageDecoder private constructor(private val bitmap: Bitmap) {
    val width: Int get() = bitmap.width
    val height: Int get() = bitmap.height

    @Suppress("UNUSED_PARAMETER")
    fun decode(region: Rect? = null, sampleSize: Int = 1): Bitmap? {
        if (region == null) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }
        val x = region.left.coerceIn(0, (bitmap.width - 1).coerceAtLeast(0))
        val y = region.top.coerceIn(0, (bitmap.height - 1).coerceAtLeast(0))
        val w = region.width().coerceAtMost(bitmap.width - x)
        val h = region.height().coerceAtMost(bitmap.height - y)
        if (w <= 0 || h <= 0) return null
        return Bitmap.createBitmap(bitmap, x, y, w, h)
    }

    fun recycle() {
        bitmap.recycle()
    }

    companion object {
        @Suppress("UNUSED_PARAMETER")
        fun newInstance(
            stream: InputStream,
            cropBorders: Boolean = false,
            displayProfile: ByteArray? = null,
        ): ImageDecoder? {
            val bmp = BitmapFactory.decodeStream(stream) ?: return null
            return ImageDecoder(bmp)
        }
    }
}
