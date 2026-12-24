package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.io.ByteArrayInputStream
import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

/**
 * [ImageDecoder] for the desktop: Java's ImageIO (PNG, JPEG, GIF, BMP). The EXIF orientation of JPEG photos is
 * applied, and transparent pixels are put on white.
 */
class AwtImageDecoder : ImageDecoder {
    override fun decode(bytes: ByteArray): Outcome<PixelImage> =
        try {
            decodeOrFailure(bytes)
        } catch (e: IOException) {
            Outcome.Failure(ImageProblem.Unreadable(e.detail), e)
        }

    private fun decodeOrFailure(bytes: ByteArray): Outcome<PixelImage> {
        // Not ImageIO.createImageInputStream: it would put a copy of the picture into the temp folder of the system.
        MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { stream ->
            val reader = ImageIO.getImageReaders(stream).asSequence().firstOrNull()
            if (reader == null) {
                return Outcome.Failure(ImageProblem.UnknownKind(FORMATS))
            }

            try {
                reader.input = stream
                if (reader.getWidth(0).toLong() * reader.getHeight(0) > PixelImage.MAX_PIXELS) {
                    return Outcome.Failure(ImageProblem.TooManyPixels(PixelImage.MAX_PIXELS / MEGAPIXEL))
                }

                val image = reader.read(0)
                val argb = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                return Outcome.Success(JpegExif.orientationOf(bytes).uprightPage(argb, image.width, image.height))
            } finally {
                reader.dispose()
            }
        }
    }

    private companion object {
        val FORMATS = listOf("PNG", "JPEG", "GIF", "BMP")
        const val MEGAPIXEL = 1024L * 1024L
    }
}
