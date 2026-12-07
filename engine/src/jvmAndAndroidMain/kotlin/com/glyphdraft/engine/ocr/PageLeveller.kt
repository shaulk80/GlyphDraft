package com.glyphdraft.engine.ocr

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Turns a whole page level, for a reader that finds its own lines: Tesseract finds no text on a page tilted by about
 * 10 degrees (#108). The PP-OCR path needs none of this, it cuts out each line along its own angle ([TextBox]).
 *
 * The tilt is told from the pixels alone, since a Hebrew-only install has no text detector: seen along the right angle,
 * the ink of the text lines falls into narrow bands with empty paper between them. Tilts up to [MAX_DEGREES] are
 * found; a page on its side or upside down is not.
 */
internal object PageLeveller {
    /** [image] turned level; the same image when its tilt is under [MIN_DEGREES] or cannot be told. */
    fun level(image: PixelImage): PixelImage {
        val degrees = tiltOf(image)
        if (abs(degrees) < MIN_DEGREES) {
            return image
        }

        // The turned canvas can be twice the page, so a large photo is made smaller first.
        val source = ImageOps.shrink(image, MAX_TURNED_SIDE)
        val radians = radiansOf(degrees)
        val canvas =
            TextBox(
                cx = source.width / 2.0,
                cy = source.height / 2.0,
                length = source.width * abs(cos(radians)) + source.height * abs(sin(radians)),
                thickness = source.width * abs(sin(radians)) + source.height * abs(cos(radians)),
                angle = radians,
            )

        return ImageOps.cropUpright(source, canvas, outside = paperColor(source))
    }

    /** The angle of the text lines of [image] in degrees, positive = turned clockwise on screen; 0 when there is no ink. */
    fun tiltOf(image: PixelImage): Double {
        val ink = Ink.of(ImageOps.shrink(image, MEASURED_SIDE))
        if (ink.count < MIN_INK_PIXELS) {
            return 0.0
        }

        val coarse = sharpest(ink, -MAX_DEGREES, MAX_DEGREES, COARSE_STEP)
        return sharpest(ink, coarse - COARSE_STEP, coarse + COARSE_STEP, FINE_STEP)
    }

    /** The angle from [from] to [to] in steps of [step] along which the ink falls into the sharpest bands. */
    private fun sharpest(ink: Ink, from: Double, to: Double, step: Double): Double {
        val steps = ((to - from) / step).roundToInt()
        return (0..steps).map { from + it * step }.maxBy { sharpness(ink, radiansOf(it)) }
    }

    /**
     * How concentrated the ink is in rows that run at [radians]: the sum of the squared ink of the rows, large when
     * they run along the text lines. A pixel is shared between the two rows it lies between.
     */
    private fun sharpness(ink: Ink, radians: Double): Double {
        val cos = cos(radians)
        val sin = sin(radians)
        val offset = ink.width.toDouble()
        val rows = DoubleArray(2 * ink.width + ink.height + 2)
        for (index in 0 until ink.count) {
            val position = ink.ys[index] * cos - ink.xs[index] * sin + offset
            val row = floor(position).toInt()
            val share = position - row
            rows[row] += 1 - share
            rows[row + 1] += share
        }

        return rows.sumOf { it * it }
    }

    /** The median of each channel: on a page of text most pixels are paper. */
    private fun paperColor(image: PixelImage): Int {
        val red = IntArray(CHANNEL_VALUES)
        val green = IntArray(CHANNEL_VALUES)
        val blue = IntArray(CHANNEL_VALUES)
        for (index in image.pixels.indices) {
            red[image.red(index)]++
            green[image.green(index)]++
            blue[image.blue(index)]++
        }

        val half = image.pixels.size / 2
        return (median(red, half) shl 16) or (median(green, half) shl 8) or median(blue, half)
    }

    private fun median(histogram: IntArray, half: Int): Int {
        var seen = 0
        for (value in histogram.indices) {
            seen += histogram[value]
            if (seen > half) {
                return value
            }
        }

        return histogram.lastIndex
    }

    private fun radiansOf(degrees: Double): Double = degrees * PI / 180

    /** The places of the ink pixels of an image of [width] by [height]. */
    private class Ink(val width: Int, val height: Int, val xs: IntArray, val ys: IntArray, val count: Int) {
        companion object {
            /** Half the side of the square around a pixel whose mean brightness it is compared with. */
            private const val REACH = 12

            /**
             * Ink is darker than its surroundings by this share of their brightness, so that it is found on dim paper
             * too, and by at least [MIN_CONTRAST] of 255, so that the grain of a dark photo is not.
             */
            private const val CONTRAST_SHARE = 0.15
            private const val MIN_CONTRAST = 8.0

            /**
             * The pixels that are clearly darker than their surroundings. Comparing with the surroundings rather than
             * with one level for the page keeps a shadow, a dim photo or a dark table around the page out of it.
             */
            fun of(image: PixelImage): Ink {
                val width = image.width
                val height = image.height
                val brightness = IntArray(image.pixels.size) { (image.red(it) + image.green(it) + image.blue(it)) / 3 }
                val sums = sumsOf(brightness, width, height)
                val xs = IntArray(brightness.size)
                val ys = IntArray(brightness.size)
                var count = 0
                for (y in 0 until height) {
                    val top = max(0, y - REACH)
                    val bottom = min(height, y + REACH + 1)
                    for (x in 0 until width) {
                        val left = max(0, x - REACH)
                        val right = min(width, x + REACH + 1)
                        val sum =
                            sums[bottom * (width + 1) + right] - sums[top * (width + 1) + right] -
                                sums[bottom * (width + 1) + left] + sums[top * (width + 1) + left]
                        val mean = sum / ((bottom - top) * (right - left))
                        if (mean - brightness[y * width + x] > max(MIN_CONTRAST, mean * CONTRAST_SHARE)) {
                            xs[count] = x
                            ys[count] = y
                            count++
                        }
                    }
                }

                return Ink(width, height, xs, ys, count)
            }

            /** The summed-area table: entry (x, y) of `width + 1` columns is the sum of all values above and left of it. */
            private fun sumsOf(values: IntArray, width: Int, height: Int): IntArray {
                val sums = IntArray((width + 1) * (height + 1))
                for (y in 0 until height) {
                    var row = 0
                    for (x in 0 until width) {
                        row += values[y * width + x]
                        sums[(y + 1) * (width + 1) + x + 1] = sums[y * (width + 1) + x + 1] + row
                    }
                }

                return sums
            }
        }
    }

    /**
     * A smaller tilt is left alone: Tesseract copes with it, turning blurs the page a little, and the lines of a
     * straight page of handwriting already measure up to 1.5 degrees.
     */
    private const val MIN_DEGREES = 2.0
    private const val MAX_DEGREES = 45.0
    private const val COARSE_STEP = 1.0
    private const val FINE_STEP = 0.25

    /** The tilt is measured on an image this large at most, which is enough to a quarter degree. */
    private const val MEASURED_SIDE = 800
    private const val MAX_TURNED_SIDE = 3000
    private const val MIN_INK_PIXELS = 100
    private const val CHANNEL_VALUES = 256
}
