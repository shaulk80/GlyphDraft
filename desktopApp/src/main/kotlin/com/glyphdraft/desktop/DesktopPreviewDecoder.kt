package com.glyphdraft.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.ocr.ImageOps
import com.glyphdraft.engine.ocr.PixelImage
import com.glyphdraft.ui.PreviewDecoder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage

/** Shows an image through the [decoder] that also reads it, so that what the user sees is what is read. */
class DesktopPreviewDecoder(
    private val decoder: ImageDecoder,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : PreviewDecoder {
    override suspend fun decode(image: ImageInput): Outcome<ImageBitmap> =
        withContext(dispatcher) {
            val outcome = decoder.decode(image.bytes).map { bitmapOf(ImageOps.shrink(it, MAX_SIDE)) }
            if (outcome is Outcome.Failure) {
                logFailure(image, outcome)
            }
            outcome
        }

    private fun bitmapOf(page: PixelImage): ImageBitmap {
        val buffer = BufferedImage(page.width, page.height, BufferedImage.TYPE_INT_RGB)
        buffer.setRGB(0, 0, page.width, page.height, page.pixels, 0, page.width)
        return buffer.toComposeImageBitmap()
    }

    private fun logFailure(image: ImageInput, failure: Outcome.Failure) {
        val message = "cannot show ${image.name}: ${failure.message}"
        val cause = failure.cause
        if (cause == null) {
            log.info(message)
        } else {
            log.error(message, cause)
        }
    }

    private companion object {
        /** Longer side of the picture that is kept: sharp at the largest zoom in a pane of 500 pixels, 64 MB at most. */
        const val MAX_SIDE = 4096
    }
}
