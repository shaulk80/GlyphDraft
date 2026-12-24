package com.glyphdraft.engine.online

import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.ocr.PixelImage
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream

/** [JpegEncoder] for the desktop, with Java's ImageIO. Nothing is written to disk. */
class AwtJpegEncoder : JpegEncoder {
    override fun encode(image: PixelImage): Outcome<ByteArray> {
        val buffered = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
        buffered.setRGB(0, 0, image.width, image.height, image.pixels, 0, image.width)
        val writer =
            ImageIO.getImageWritersByFormatName("jpeg").asSequence().firstOrNull()
                ?: return Outcome.Failure(ImageProblem.NotPrepared("this Java runtime cannot write JPEG images"))

        val bytes = ByteArrayOutputStream()
        return try {
            // The memory stream: ImageIO's default one keeps a cache file in the temp folder.
            MemoryCacheImageOutputStream(bytes).use { stream ->
                val parameters = writer.defaultWriteParam
                parameters.compressionMode = ImageWriteParam.MODE_EXPLICIT
                parameters.compressionQuality = JpegEncoder.QUALITY / PERCENT
                writer.output = stream
                writer.write(null, IIOImage(buffered, null, null), parameters)
            }
            Outcome.Success(bytes.toByteArray())
        } catch (e: IOException) {
            Outcome.Failure(ImageProblem.NotPrepared(e.detail), e)
        } finally {
            writer.dispose()
        }
    }

    private companion object {
        const val PERCENT = 100f
    }
}
