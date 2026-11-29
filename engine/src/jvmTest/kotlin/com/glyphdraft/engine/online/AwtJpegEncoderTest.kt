package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.PixelImage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AwtJpegEncoderTest {
    @Test
    fun theImageComesBackFromItsJpegWithoutMetadata() {
        val width = 64
        val height = 32
        val image = PixelImage(width, height, IntArray(width * height) { if (it % width < width / 2) 0xC02010 else PixelImage.WHITE })

        val bytes = (AwtJpegEncoder().encode(image) as Outcome.Success).value

        val decoded = (AwtImageDecoder().decode(bytes) as Outcome.Success).value
        assertEquals(width to height, decoded.width to decoded.height)
        // JPEG is lossy: the colours away from the edge between them are close to what they were.
        for ((x, y) in listOf(4 to 4, 60 to 28)) {
            val index = y * width + x
            assertTrue(abs(decoded.red(index) - image.red(index)) <= TOLERANCE, "red at $x, $y")
            assertTrue(abs(decoded.green(index) - image.green(index)) <= TOLERANCE, "green at $x, $y")
        }
        assertFalse("Exif" in bytes.toString(Charsets.ISO_8859_1))
    }

    private companion object {
        const val TOLERANCE = 6
    }
}
