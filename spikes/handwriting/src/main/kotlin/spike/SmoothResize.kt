package spike

import com.glyphdraft.engine.ocr.PixelImage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** The interpolation kernels of Pillow that the TrOCR preprocessor configurations name (`resample` 2 and 3). */
enum class Kernel(val support: Double, val weight: (Double) -> Double) {
    BILINEAR(1.0, { x -> max(0.0, 1.0 - abs(x)) }),
    BICUBIC(2.0, { x ->
        val a = -0.5
        val d = abs(x)
        when {
            d < 1 -> ((a + 2) * d - (a + 3)) * d * d + 1
            d < 2 -> (((d - 5) * d + 8) * d - 4) * a
            else -> 0.0
        }
    }),
}

/**
 * Resize with anti-aliasing, as Pillow does it: when shrinking, the kernel is widened so that every source pixel counts.
 * A line of 2000 by 100 pixels goes into a square of 384, so the product's plain bilinear resize would skip pixels.
 */
object SmoothResize {
    fun resize(source: PixelImage, width: Int, height: Int, kernel: Kernel): PixelImage {
        val columns = taps(source.width, width, kernel)
        val wide = IntArray(width * source.height)
        for (y in 0 until source.height) {
            for (x in 0 until width) {
                wide[y * width + x] = blend(columns[x]) { source.pixels[y * source.width + it] }
            }
        }

        val rows = taps(source.height, height, kernel)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = blend(rows[y]) { wide[it * width + x] }
            }
        }

        return PixelImage(width, height, pixels)
    }

    /** The source positions that make one target position, and their weights (they add up to 1). */
    private class Taps(val first: Int, val weights: DoubleArray)

    private fun taps(from: Int, to: Int, kernel: Kernel): List<Taps> {
        val scale = from.toDouble() / to
        val widening = max(1.0, scale)
        val reach = kernel.support * widening

        return List(to) { target ->
            val centre = (target + 0.5) * scale
            val first = max(0, floor(centre - reach).toInt())
            val end = minOf(from, ceil(centre + reach).toInt())
            val weights = DoubleArray(end - first) { kernel.weight((first + it + 0.5 - centre) / widening) }
            val total = weights.sum()
            Taps(first, DoubleArray(weights.size) { weights[it] / total })
        }
    }

    private inline fun blend(taps: Taps, pixelAt: (Int) -> Int): Int {
        var red = 0.0
        var green = 0.0
        var blue = 0.0
        for (i in taps.weights.indices) {
            val color = pixelAt(taps.first + i)
            val weight = taps.weights[i]
            red += weight * ((color shr 16) and 0xFF)
            green += weight * ((color shr 8) and 0xFF)
            blue += weight * (color and 0xFF)
        }

        return (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
    }

    private fun channel(value: Double): Int = value.roundToInt().coerceIn(0, 255)
}
