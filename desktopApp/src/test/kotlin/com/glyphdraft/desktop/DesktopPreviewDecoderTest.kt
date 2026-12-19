package com.glyphdraft.desktop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.ocr.AwtImageDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DesktopPreviewDecoderTest {
    private val log = FileLog(Files.createTempDirectory("glyphdraft-preview").resolve("glyphdraft.log"))
    private val previews = DesktopPreviewDecoder(AwtImageDecoder(), log, Dispatchers.Unconfined)

    private fun decode(bytes: ByteArray): Outcome<ImageBitmap> = runBlocking { previews.decode(ImageInput("scan.png", bytes)) }

    /** A PNG file with its left half in red and its right half in black. */
    private fun halfRed(width: Int, height: Int): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until height) {
            for (x in 0 until width / 2) {
                image.setRGB(x, y, 0xFF0000)
            }
        }
        val bytes = ByteArrayOutputStream()
        ImageIO.write(image, "png", bytes)
        return bytes.toByteArray()
    }

    @Test
    fun theColoursStayAndOnlyALargeImageIsMadeSmaller() {
        val cases = listOf((40 to 20) to (40 to 20), (8192 to 64) to (4096 to 32))

        for ((size, expected) in cases) {
            val bitmap = assertIs<Outcome.Success<ImageBitmap>>(decode(halfRed(size.first, size.second))).value

            assertEquals(expected, bitmap.width to bitmap.height)
            val pixels = bitmap.toPixelMap()
            assertEquals(Color.Red to Color.Black, pixels[bitmap.width / 4, 5] to pixels[bitmap.width * 3 / 4, 5])
        }
    }

    @Test
    fun aFileThatIsNoImageIsAFailure() {
        assertIs<Outcome.Failure>(decode("hello".toByteArray()))
    }
}
