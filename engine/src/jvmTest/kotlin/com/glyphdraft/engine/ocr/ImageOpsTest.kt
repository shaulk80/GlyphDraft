package com.glyphdraft.engine.ocr

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ImageOpsTest {
    private fun red(image: PixelImage, x: Int, y: Int) = image.red(y * image.width + x)

    private fun green(image: PixelImage, x: Int, y: Int) = image.green(y * image.width + x)

    @Test
    fun shrinkBringsTheLongerSideDownAndLeavesSmallImagesAlone() {
        val cases =
            listOf(
                Triple(100 to 40, 50, 50 to 20),
                Triple(40 to 100, 50, 20 to 50),
                Triple(4000 to 3000, 2048, 2048 to 1536),
                Triple(1000 to 1, 10, 10 to 1),
                Triple(50 to 20, 50, 50 to 20),
                Triple(10 to 5, 50, 10 to 5),
            )

        for ((size, longSide, expected) in cases) {
            val shrunk = ImageOps.shrink(TestImages.solid(size.first, size.second, 0x336699), longSide)

            assertEquals(expected, shrunk.width to shrunk.height, "$size to $longSide")
            assertEquals(setOf(0x336699), shrunk.pixels.toSet(), "$size to $longSide")
        }
    }

    @Test
    fun shrinkAveragesThePixelsThatItCovers() {
        // A black line one pixel wide on white must not vanish.
        val image = PixelImage(8, 2, IntArray(16) { if (it % 8 == 1) 0x000000 else PixelImage.WHITE })

        val shrunk = ImageOps.shrink(image, 2)

        assertContentEquals(intArrayOf(0xBFBFBF, PixelImage.WHITE), shrunk.pixels)
    }

    @Test
    fun turnMovesEveryPixelClockwise() {
        // 1 2 3
        // 4 5 6
        val image = PixelImage(3, 2, intArrayOf(1, 2, 3, 4, 5, 6))
        val cases =
            listOf(
                Triple(0, 3, intArrayOf(1, 2, 3, 4, 5, 6)),
                Triple(1, 2, intArrayOf(4, 1, 5, 2, 6, 3)),
                Triple(2, 3, intArrayOf(6, 5, 4, 3, 2, 1)),
                Triple(3, 2, intArrayOf(3, 6, 2, 5, 1, 4)),
            )

        for ((quarterTurns, width, expected) in cases) {
            val turned = ImageOps.turn(image, quarterTurns)

            assertEquals(width to 6 / width, turned.width to turned.height, "$quarterTurns")
            assertContentEquals(expected, turned.pixels, "$quarterTurns")
        }
    }

    @Test
    fun resizeToTheSameSizeKeepsEveryPixel() {
        val image = TestImages.gradient(12, 9)

        assertContentEquals(image.pixels, ImageOps.resize(image, 12, 9).pixels)
    }

    @Test
    fun resizeKeepsASolidColourAtAnySize() {
        val image = TestImages.solid(10, 6, 0x336699)

        for ((width, height) in listOf(5 to 3, 20 to 12, 7 to 11)) {
            val resized = ImageOps.resize(image, width, height)

            assertEquals(width, resized.width)
            assertEquals(height, resized.height)
            assertEquals(setOf(0x336699), resized.pixels.toSet(), "$width x $height")
        }
    }

    @Test
    fun cropOfALevelBoxIsThePartUnderIt() {
        val image = TestImages.gradient(20, 20)

        // 4 x 2 box whose pixel centres fall on the pixels x = 3..6, y = 5..6.
        val crop = ImageOps.cropUpright(image, TextBox(cx = 4.5, cy = 5.5, length = 4.0, thickness = 2.0, angle = 0.0))

        assertEquals(4, crop.width)
        assertEquals(2, crop.height)
        for (y in 0..1) {
            for (x in 0..3) {
                assertEquals((3 + x) * 10, red(crop, x, y), "red at $x, $y")
                assertEquals((5 + y) * 10, green(crop, x, y), "green at $x, $y")
            }
        }
    }

    @Test
    fun cropOfABoxTurnedAQuarterReadsDownwards() {
        val image = TestImages.gradient(20, 20)

        // The text direction points down the image, so the crop's rows run down: its x axis is the image's y axis.
        val crop = ImageOps.cropUpright(image, TextBox(cx = 4.5, cy = 5.5, length = 4.0, thickness = 2.0, angle = Math.PI / 2))

        assertEquals(50, red(crop, 0, 0))
        assertEquals(40, green(crop, 0, 0))
        assertEquals(50, red(crop, 3, 0))
        assertEquals(70, green(crop, 3, 0))
        assertEquals(40, red(crop, 0, 1))
    }

    @Test
    fun partsOfABoxOutsideTheImageAreWhite() {
        val image = TestImages.solid(10, 10, 0x000000)

        val crop = ImageOps.cropUpright(image, TextBox(cx = 100.0, cy = 100.0, length = 6.0, thickness = 4.0, angle = 0.3))

        assertEquals(setOf(PixelImage.WHITE), crop.pixels.toSet())
    }
}
