package com.glyphdraft.engine.ocr

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pixel operations of the pipeline, written out so that the JVM and Android give the same numbers. */
object ImageOps {
    private const val SPREAD_BLOCK = 4
    private const val CHANNEL_MAX = 0xFF

    /** Bilinear resize; pixel centres map to pixel centres, as Java 2D does. */
    fun resize(source: PixelImage, width: Int, height: Int): PixelImage {
        val scaleX = source.width.toDouble() / width
        val scaleY = source.height.toDouble() / height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val sy = (y + 0.5) * scaleY - 0.5
            for (x in 0 until width) {
                val sx = (x + 0.5) * scaleX - 0.5
                pixels[y * width + x] = sample(source, sx, sy, outside = null)
            }
        }

        return PixelImage(width, height, pixels)
    }

    /**
     * [source] with its longer side brought down to [longSide], each new pixel the mean of the pixels it covers, which
     * keeps thin pen strokes that [resize] would break up. The same image when its longer side is not larger.
     */
    fun shrink(source: PixelImage, longSide: Int): PixelImage {
        val scale = longSide.toDouble() / max(source.width, source.height)
        if (scale >= 1) {
            return source
        }

        val width = max(1, (source.width * scale).roundToInt())
        val height = max(1, (source.height * scale).roundToInt())
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rows = covered(y, height, source.height)
            for (x in 0 until width) {
                pixels[y * width + x] = mean(source, covered(x, width, source.width), rows)
            }
        }

        return PixelImage(width, height, pixels)
    }

    /** [source] turned clockwise by [quarterTurns] of 90 degrees (0 to 3), pixel by pixel; the same image for 0. */
    fun turn(source: PixelImage, quarterTurns: Int): PixelImage {
        if (quarterTurns == 0) {
            return source
        }

        val sideways = quarterTurns % 2 == 1
        val width = if (sideways) source.height else source.width
        val height = if (sideways) source.width else source.height
        val lastColumn = source.width - 1
        val lastRow = source.height - 1
        val pixels = IntArray(source.pixels.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index =
                    when (quarterTurns) {
                        1 -> (lastRow - x) * source.width + y
                        2 -> (lastRow - y) * source.width + lastColumn - x
                        else -> x * source.width + lastColumn - y
                    }
                pixels[y * width + x] = source.pixels[index]
            }
        }

        return PixelImage(width, height, pixels)
    }

    /**
     * How far [source] is from one colour: the largest difference, in red, green or blue, between the means of its
     * blocks of [SPREAD_BLOCK] by [SPREAD_BLOCK] pixels. The means even out the noise of a camera; a pen stroke stays.
     */
    fun colourSpread(source: PixelImage): Int {
        val lowest = intArrayOf(CHANNEL_MAX, CHANNEL_MAX, CHANNEL_MAX)
        val highest = intArrayOf(0, 0, 0)
        for (top in 0 until source.height step SPREAD_BLOCK) {
            val rows = top until min(top + SPREAD_BLOCK, source.height)
            for (left in 0 until source.width step SPREAD_BLOCK) {
                val colour = mean(source, left until min(left + SPREAD_BLOCK, source.width), rows)
                for (channel in lowest.indices) {
                    val value = (colour shr (8 * channel)) and CHANNEL_MAX
                    lowest[channel] = min(lowest[channel], value)
                    highest[channel] = max(highest[channel], value)
                }
            }
        }

        return lowest.indices.maxOf { highest[it] - lowest[it] }
    }

    /** The old positions that the new position [index] of [count] stands for, out of [sourceCount]; at least one. */
    private fun covered(index: Int, count: Int, sourceCount: Int): IntRange {
        val first = (index.toLong() * sourceCount / count).toInt()
        val end = ((index + 1L) * sourceCount / count).toInt()
        return first until max(first + 1, end)
    }

    private fun mean(image: PixelImage, columns: IntRange, rows: IntRange): Int {
        var red = 0
        var green = 0
        var blue = 0
        for (y in rows) {
            for (x in columns) {
                val index = y * image.width + x
                red += image.red(index)
                green += image.green(index)
                blue += image.blue(index)
            }
        }

        val count = (columns.last - columns.first + 1) * (rows.last - rows.first + 1)
        val half = count / 2
        return (((red + half) / count) shl 16) or (((green + half) / count) shl 8) or ((blue + half) / count)
    }

    /**
     * Cuts the oriented [box] out of [source] and turns it upright: the result is `length` by `thickness` pixels and
     * its rows run along the text. Parts of the box outside the image have the colour [outside].
     */
    fun cropUpright(source: PixelImage, box: TextBox, outside: Int = PixelImage.WHITE): PixelImage {
        val width = max(1, box.length.roundToInt())
        val height = max(1, box.thickness.roundToInt())
        val cos = cos(box.angle)
        val sin = sin(box.angle)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val v = y + 0.5 - height / 2.0
            for (x in 0 until width) {
                val u = x + 0.5 - width / 2.0
                val sx = box.cx + u * cos - v * sin
                val sy = box.cy + u * sin + v * cos
                pixels[y * width + x] = sample(source, sx, sy, outside)
            }
        }

        return PixelImage(width, height, pixels)
    }

    /**
     * Bilinear value at [x], [y] (pixel centres at integers). Outside the image the colour [outside] counts, or the
     * nearest edge pixel when that is null.
     */
    private fun sample(image: PixelImage, x: Double, y: Double, outside: Int?): Int {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        var red = 0.0
        var green = 0.0
        var blue = 0.0
        for (dy in 0..1) {
            for (dx in 0..1) {
                val weight = (if (dx == 0) 1 - fx else fx) * (if (dy == 0) 1 - fy else fy)
                val color = pixelAt(image, x0 + dx, y0 + dy, outside)
                red += weight * ((color shr 16) and 0xFF)
                green += weight * ((color shr 8) and 0xFF)
                blue += weight * (color and 0xFF)
            }
        }

        return (red.roundToInt() shl 16) or (green.roundToInt() shl 8) or blue.roundToInt()
    }

    private fun pixelAt(image: PixelImage, x: Int, y: Int, outside: Int?): Int {
        if (outside == null) {
            return image.pixels[y.coerceIn(0, image.height - 1) * image.width + x.coerceIn(0, image.width - 1)]
        }

        val inside = x >= 0 && y >= 0 && x < image.width && y < image.height
        if (!inside) {
            return outside
        }

        return image.pixels[y * image.width + x]
    }
}
