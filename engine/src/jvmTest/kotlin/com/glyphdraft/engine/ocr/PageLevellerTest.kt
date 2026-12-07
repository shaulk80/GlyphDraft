package com.glyphdraft.engine.ocr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PageLevellerTest {
    /** Lines of dashes, as words on a page. */
    private fun page(width: Int = 600, height: Int = 400, paper: Int = PixelImage.WHITE, ink: Int = 0): PixelImage =
        PixelImage(
            width,
            height,
            IntArray(width * height) {
                val x = it % width
                val y = it / width
                val written = x in 60 until width - 60 && y in 60 until height - 60 && y % 40 < 8 && x % 50 < 36
                if (written) ink else paper
            },
        )

    @Test
    fun theTiltOfTheLinesIsFound() {
        for (degrees in listOf(-40.0, -28.0, -10.0, -3.0, 0.0, 1.5, 10.0, 28.0, 40.0)) {
            val tilt = PageLeveller.tiltOf(turned(page(), degrees))

            assertEquals(degrees, tilt, 0.5, "turned by $degrees degrees")
        }
    }

    @Test
    fun theTiltIsFoundOnADimPhoto() {
        val dim = page(paper = 0x5A5A50, ink = 0x232320)

        assertEquals(12.0, PageLeveller.tiltOf(turned(dim, 12.0)), 0.5)
    }

    @Test
    fun aTiltedPageIsTurnedLevel() {
        val level = PageLeveller.level(turned(page(), 20.0))

        assertEquals(0.0, PageLeveller.tiltOf(level), 0.5)
    }

    @Test
    fun aPageThatIsLevelOrHasNoInkIsLeftAsItIs() {
        val cases = listOf("level" to page(), "nearly level" to turned(page(), 0.5), "blank" to TestImages.solid(300, 200, 0x808080))

        for ((name, image) in cases) {
            assertSame(image, PageLeveller.level(image), name)
        }
    }

    @Test
    fun theCornersThatTheTurnAddsHaveTheColourOfThePaper() {
        val level = PageLeveller.level(turned(page(paper = 0xC8C0B0), 20.0))

        assertEquals(0xC8C0B0, level.pixels.first())
    }

    @Test
    fun aLargePhotoIsMadeSmallerBeforeItIsTurned() {
        val level = PageLeveller.level(turned(page(width = 4000, height = 3000), 20.0))

        assertTrue(level.width < 4500 && level.height < 4500, "${level.width} x ${level.height}")
    }
}
