package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.PixelImage

/**
 * Writes an image as a JPEG without metadata, so that what is sent online holds the picture only (a photo can carry the
 * place where it was taken). The JVM and Android have one implementation each.
 */
interface JpegEncoder {
    fun encode(image: PixelImage): Outcome<ByteArray>

    companion object {
        /** In percent; the quality the handwriting fixtures were saved with, which the accuracy figures are about. */
        const val QUALITY = 85
    }
}
