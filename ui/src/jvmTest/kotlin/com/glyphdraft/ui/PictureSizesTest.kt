package com.glyphdraft.ui

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toPixelMap
import kotlin.test.Test
import kotlin.test.assertEquals

class PictureSizesTest {
    /** White, with a black line of one pixel in every eight columns. */
    private fun strokes(width: Int, height: Int): ImageBitmap {
        val bitmap = ImageBitmap(width, height)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.White })
        for (x in 0 until width step 8) {
            canvas.drawRect(x.toFloat(), 0f, x + 1f, height.toFloat(), Paint().apply { color = Color.Black })
        }
        return bitmap
    }

    @Test
    fun theCopyIsTheSmallestThatIsLargeEnough() {
        val sizes = PictureSizes.of(strokes(2048, 1024))
        val cases = listOf(5000 to 2048, 2048 to 2048, 1025 to 2048, 1024 to 1024, 500 to 512, 256 to 256, 10 to 256)

        for ((width, expected) in cases) {
            assertEquals(expected, sizes.atLeast(width).width, "$width")
        }
        assertEquals(128, sizes.atLeast(256).height)
    }

    @Test
    fun noThinStrokeIsLostInACopy() {
        val small = PictureSizes.of(strokes(2048, 64)).atLeast(256).toPixelMap()

        // One column of eight was black, so each column of the copy is an eighth darker than white.
        val shades = (0 until small.width).map { (small[it, 4].red * 8).toInt() }.toSet()
        assertEquals(setOf(7), shades)
    }

    @Test
    fun aPictureThatIsHardlyThereIsNoProblem() {
        assertEquals(1, PictureSizes.of(strokes(1, 3000)).atLeast(1).width)
    }
}
