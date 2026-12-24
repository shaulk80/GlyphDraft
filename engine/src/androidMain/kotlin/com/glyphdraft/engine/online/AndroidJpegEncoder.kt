package com.glyphdraft.engine.online

import android.graphics.Bitmap
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.PixelImage
import java.io.ByteArrayOutputStream

/** [JpegEncoder] for Android, with `Bitmap.compress`. */
class AndroidJpegEncoder : JpegEncoder {
    override fun encode(image: PixelImage): Outcome<ByteArray> {
        val bitmap =
            try {
                val opaque = IntArray(image.pixels.size) { image.pixels[it] or ALPHA }
                Bitmap.createBitmap(opaque, image.width, image.height, Bitmap.Config.ARGB_8888)
            } catch (e: OutOfMemoryError) {
                return Outcome.Failure(ImageProblem.TooLargeForMemory, e)
            }

        val bytes = ByteArrayOutputStream()
        val written = bitmap.compress(Bitmap.CompressFormat.JPEG, JpegEncoder.QUALITY, bytes)
        bitmap.recycle()
        if (!written) {
            return Outcome.Failure(ImageProblem.NotPrepared(detail = null))
        }

        return Outcome.Success(bytes.toByteArray())
    }

    private companion object {
        /** An opaque alpha channel for a `0xRRGGBB` pixel. */
        const val ALPHA = 0xFF shl 24
    }
}
