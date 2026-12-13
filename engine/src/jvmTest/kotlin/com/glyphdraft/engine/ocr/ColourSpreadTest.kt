package com.glyphdraft.engine.ocr

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.online.OnlineOcrEngine
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [ImageOps.colourSpread] against what [OnlineOcrEngine] takes for a picture of one colour (decision 0053). */
class ColourSpreadTest {
    @Test
    fun aPictureWithNothingOnItIsOfOneColour() {
        val noise = Random(1)
        val cases =
            mapOf(
                "black" to picture { BLACK },
                "a flat colour" to picture { 0x3060C0 },
                "a soft shade" to picture { x -> grey(20 + x / 40) },
                "the noise of a dark camera photo" to picture { grey(12 + noise.nextInt(-6, 7)) },
            )

        for ((name, image) in cases) {
            val spread = ImageOps.colourSpread(image)

            assertTrue(spread <= OnlineOcrEngine.ONE_COLOUR_SPREAD, "$name: $spread")
        }
    }

    @Test
    fun aPictureWithAStrokeOnItIsNot() {
        val cases =
            mapOf(
                "a thin faint stroke" to stroked(PixelImage.WHITE, grey(175)),
                "a light stroke on black" to stroked(BLACK, grey(90)),
                // Red and green of about the same brightness.
                "a stroke that only differs in colour" to stroked(0xC83C3C, 0x3C823C),
            )

        for ((name, image) in cases) {
            val spread = ImageOps.colourSpread(image)

            assertTrue(spread > OnlineOcrEngine.ONE_COLOUR_SPREAD, "$name: $spread")
        }
    }

    @Test
    fun theSpreadIsTheLargestDifferenceOfAChannel() {
        val halves = picture { x -> if (x < WIDTH / 2) 0x102030 else 0x182060 }

        assertEquals(0x30, ImageOps.colourSpread(halves))
    }

    /** No page of the fixtures may be taken for empty, and by a wide margin. */
    @Test
    fun everyFixtureImageIsFarFromOneColour() {
        val decoder = AwtImageDecoder()
        val images =
            listOf("", "handwriting", "photos")
                .flatMap { File(TestModels.fixtures, it).listFiles().orEmpty().toList() }
                .filter { it.extension in setOf("png", "jpg") }
        assertTrue(images.size > 50, "${images.size} images")

        val spreads =
            images.associate { file ->
                val decoded = decoder.decode(file.readBytes()) as Outcome.Success
                file.name to ImageOps.colourSpread(ImageOps.shrink(decoded.value, OnlineOcrEngine.LONG_SIDE))
            }

        val faintest = spreads.minBy { it.value }
        println("ColourSpreadTest: ${images.size} images, the smallest spread is ${faintest.value} (${faintest.key})")
        assertTrue(faintest.value > 3 * OnlineOcrEngine.ONE_COLOUR_SPREAD, "$faintest")
    }

    /** A picture whose pixels have the colour that [colourAt] gives for their column. */
    private fun picture(colourAt: (x: Int) -> Int): PixelImage =
        PixelImage(WIDTH, HEIGHT, IntArray(WIDTH * HEIGHT) { colourAt(it % WIDTH) })

    /** A [background] with one upright stroke of [ink], two pixels wide. */
    private fun stroked(background: Int, ink: Int): PixelImage = picture { x -> if (x == 101 || x == 102) ink else background }

    private fun grey(value: Int): Int = (value shl 16) or (value shl 8) or value

    private companion object {
        const val BLACK = 0
        const val WIDTH = 400
        const val HEIGHT = 300
    }
}
