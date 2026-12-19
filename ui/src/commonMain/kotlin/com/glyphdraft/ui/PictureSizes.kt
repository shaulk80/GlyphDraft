package com.glyphdraft.ui

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max

private const val SMALLEST_SIDE = 256

/**
 * A picture with copies of itself, each half as large as the one before. Drawn much smaller than it is, a picture loses
 * pen strokes and whole letters, because only a few of its pixels are looked at, whatever the [FilterQuality]; from a
 * copy that is less than twice too large it does not.
 */
internal class PictureSizes private constructor(private val sizes: List<ImageBitmap>) {
    val full: ImageBitmap get() = sizes.first()

    /** The smallest copy that is at least [width] wide, else the picture itself. */
    fun atLeast(width: Int): ImageBitmap = sizes.lastOrNull { it.width >= width } ?: full

    companion object {
        /** Takes a moment for a large picture: not for the UI thread. */
        fun of(picture: ImageBitmap): PictureSizes =
            PictureSizes(generateSequence(picture) { if (max(it.width, it.height) > SMALLEST_SIDE) halved(it) else null }.toList())

        private fun halved(picture: ImageBitmap): ImageBitmap {
            val size = IntSize(max(1, picture.width / 2), max(1, picture.height / 2))
            val half = ImageBitmap(size.width, size.height)
            // At half the size this filter gives the mean of each block of 2 by 2 pixels.
            val paint = Paint().apply { filterQuality = FilterQuality.Low }
            Canvas(half).drawImageRect(picture, dstOffset = IntOffset.Zero, dstSize = size, paint = paint)
            return half
        }
    }
}
