package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteOrder
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AwtImageDecoderTest {
    private val decoder = AwtImageDecoder()

    private fun png(image: BufferedImage): ByteArray {
        val bytes = ByteArrayOutputStream()
        ImageIO.write(image, "png", bytes)
        return bytes.toByteArray()
    }

    @Test
    fun pixelsComeBackAsRgbRowByRow() {
        val image = BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB)
        val colors = intArrayOf(0xFF0000, 0x00FF00, 0x0000FF, 0x102030, 0xFFFFFF, 0x000000)
        for (i in colors.indices) {
            image.setRGB(i % 3, i / 3, colors[i])
        }

        val decoded = (decoder.decode(png(image)) as Outcome.Success).value

        assertEquals(3, decoded.width)
        assertEquals(2, decoded.height)
        assertContentEquals(colors, decoded.pixels)
    }

    @Test
    fun transparentPixelsAreBlendedWithWhite() {
        val image = BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, 0x00000000) // fully transparent
        image.setRGB(1, 0, 0x80000000.toInt()) // black, alpha 128
        image.setRGB(2, 0, 0xFF336699.toInt()) // opaque

        val decoded = (decoder.decode(png(image)) as Outcome.Success).value

        assertEquals(0xFFFFFF, decoded.pixels[0])
        assertEquals(0x7F7F7F, decoded.pixels[1])
        assertEquals(0x336699, decoded.pixels[2])
    }

    @Test
    fun bytesThatAreNotAnImageAreAFailure() {
        val cases = mapOf("empty" to ByteArray(0), "text" to "hello".toByteArray(), "cut off" to png(BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB)).copyOf(30))

        for ((name, bytes) in cases) {
            assertIs<Outcome.Failure>(decoder.decode(bytes), name)
        }
    }

    /**
     * A page of 2 by 3 blocks of different grays, saved as a JPEG with each EXIF orientation: [expected] lists the
     * blocks of the upright page row by row, as indexes into the stored one (0 1 / 2 3 / 4 5).
     */
    @Test
    fun thePhotoIsTurnedAndMirroredAsItsExifOrientationSays() {
        class Case(val orientation: Int, val columns: Int, val expected: List<Int>)

        val cases =
            listOf(
                Case(1, 2, listOf(0, 1, 2, 3, 4, 5)),
                Case(2, 2, listOf(1, 0, 3, 2, 5, 4)),
                Case(3, 2, listOf(5, 4, 3, 2, 1, 0)),
                Case(4, 2, listOf(4, 5, 2, 3, 0, 1)),
                Case(5, 3, listOf(0, 2, 4, 1, 3, 5)),
                Case(6, 3, listOf(4, 2, 0, 5, 3, 1)),
                Case(7, 3, listOf(5, 3, 1, 4, 2, 0)),
                Case(8, 3, listOf(1, 3, 5, 0, 2, 4)),
            )
        val stored = ExifJpeg.jpeg(blocks())

        for (case in cases) {
            for (order in listOf(ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN)) {
                val photo = ExifJpeg.withSegment(stored, ExifJpeg.exifSegment(case.orientation, order))

                val decoded = (decoder.decode(photo) as Outcome.Success).value

                val name = "orientation ${case.orientation}, $order"
                assertEquals(case.columns * BLOCK, decoded.width, name)
                assertEquals(6 / case.columns * BLOCK, decoded.height, name)
                assertEquals(case.expected, blocksOf(decoded), name)
            }
        }
    }

    /** Damaged or unusual metadata must not cost the user the read: the page is taken as it is stored. */
    @Test
    fun aPhotoWithoutAUsableOrientationIsTakenAsStored() {
        val stored = ExifJpeg.jpeg(blocks())
        val turned = ExifJpeg.exifSegment(6)
        val cases =
            mapOf(
                "no EXIF data" to stored,
                "value 0" to ExifJpeg.withSegment(stored, ExifJpeg.exifSegment(0)),
                "value 9" to ExifJpeg.withSegment(stored, ExifJpeg.exifSegment(9)),
                "another tag" to ExifJpeg.withSegment(stored, ExifJpeg.exifSegment(6, tag = 0x0128)),
                "not EXIF" to ExifJpeg.withSegment(stored, ExifJpeg.segment(ExifJpeg.APP1, "http://ns.adobe.com/xap/1.0/".toByteArray())),
                "EXIF cut off" to ExifJpeg.withSegment(stored, ExifJpeg.segment(ExifJpeg.APP1, turned.copyOfRange(4, 22))),
                "EXIF header only" to ExifJpeg.withSegment(stored, ExifJpeg.segment(ExifJpeg.APP1, turned.copyOfRange(4, 10))),
            )

        for ((name, photo) in cases) {
            val decoded = assertIs<Outcome.Success<PixelImage>>(decoder.decode(photo), name).value

            assertEquals(listOf(0, 1, 2, 3, 4, 5), blocksOf(decoded), name)
        }
    }

    @Test
    fun theOrientationIsFoundBehindOtherSegments() {
        val behindXmp =
            ExifJpeg.segment(ExifJpeg.APP1, "http://ns.adobe.com/xap/1.0/".toByteArray()) + ExifJpeg.exifSegment(3)

        val decoded = (decoder.decode(ExifJpeg.withSegment(ExifJpeg.jpeg(blocks()), behindXmp)) as Outcome.Success).value

        assertEquals(listOf(5, 4, 3, 2, 1, 0), blocksOf(decoded))
    }

    private fun blocks(): BufferedImage {
        val image = BufferedImage(2 * BLOCK, 3 * BLOCK, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val gray = (y / BLOCK * 2 + x / BLOCK) * GRAY_STEP
                image.setRGB(x, y, gray * 0x010101)
            }
        }

        return image
    }

    /** Which block of [blocks] is at each block position of [page], told by the gray at its centre (JPEG is lossy). */
    private fun blocksOf(page: PixelImage): List<Int> =
        (BLOCK / 2 until page.height step BLOCK).flatMap { y ->
            (BLOCK / 2 until page.width step BLOCK).map { x -> (page.blue(y * page.width + x) + GRAY_STEP / 2) / GRAY_STEP }
        }

    @Test
    fun theTurnOfTheUserComesAfterTheExifOrientation() {
        val photo = ExifJpeg.withSegment(ExifJpeg.jpeg(blocks()), ExifJpeg.exifSegment(6))
        val image = ImageInput("photo.jpg", photo).turned()

        val decoded = (decoder.decode(image) as Outcome.Success).value

        // Orientation 6 and one more turn are half a turn of the stored blocks.
        assertEquals(listOf(5, 4, 3, 2, 1, 0), blocksOf(decoded))
    }

    /** With a cache folder that does not exist, ImageIO fails as soon as it wants to write a copy of the picture (#69). */
    @Test
    fun noCopyOfThePictureIsWrittenWhileItIsDecoded() {
        val picture = png(BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB))
        val missing = Files.createTempDirectory("glyphdraft-cache")
        ImageIO.setCacheDirectory(missing.toFile())
        Files.delete(missing)
        try {
            assertIs<Outcome.Success<PixelImage>>(decoder.decode(picture))
        } finally {
            ImageIO.setCacheDirectory(null)
        }
    }

    @Test
    fun aFixtureImageIsDecodedAtItsFullSize() {
        val decoded = (decoder.decode(File("src/test/resources/fixtures/en-clean.png").readBytes()) as Outcome.Success).value

        assertEquals(1100, decoded.width)
    }

    private companion object {
        /** Side of one block in pixels; a multiple of the JPEG block of 8, so that the blocks stay apart. */
        const val BLOCK = 16
        const val GRAY_STEP = 45
    }
}
