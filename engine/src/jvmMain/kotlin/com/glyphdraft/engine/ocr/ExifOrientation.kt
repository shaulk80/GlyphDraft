package com.glyphdraft.engine.ocr

/**
 * How the stored pixels of a photo are turned and mirrored to stand upright. The entries are the values 1 to 8 of the
 * EXIF orientation tag, in this order, named as Android names them. [swapsAxes]: the columns of the upright page are
 * the rows of the stored image. [mirrorsX], [mirrorsY]: the stored columns or rows are taken from the far end.
 */
internal enum class ExifOrientation(
    private val swapsAxes: Boolean,
    private val mirrorsX: Boolean,
    private val mirrorsY: Boolean,
) {
    NORMAL(swapsAxes = false, mirrorsX = false, mirrorsY = false),
    FLIP_HORIZONTAL(swapsAxes = false, mirrorsX = true, mirrorsY = false),
    ROTATE_180(swapsAxes = false, mirrorsX = true, mirrorsY = true),
    FLIP_VERTICAL(swapsAxes = false, mirrorsX = false, mirrorsY = true),
    TRANSPOSE(swapsAxes = true, mirrorsX = false, mirrorsY = false),
    ROTATE_90(swapsAxes = true, mirrorsX = false, mirrorsY = true),
    TRANSVERSE(swapsAxes = true, mirrorsX = true, mirrorsY = true),
    ROTATE_270(swapsAxes = true, mirrorsX = true, mirrorsY = false),
    ;

    /** The upright page of a stored image of [width] by [height] `0xAARRGGBB` pixels, put on white. */
    fun uprightPage(argb: IntArray, width: Int, height: Int): PixelImage {
        val pageWidth = if (swapsAxes) height else width
        val pageHeight = if (swapsAxes) width else height
        val pixels =
            IntArray(argb.size) { index ->
                val x = index % pageWidth
                val y = index / pageWidth
                val column = if (swapsAxes) y else x
                val row = if (swapsAxes) x else y
                val storedColumn = if (mirrorsX) width - 1 - column else column
                val storedRow = if (mirrorsY) height - 1 - row else row
                PixelImage.onWhite(argb[storedRow * width + storedColumn])
            }
        return PixelImage(pageWidth, pageHeight, pixels)
    }

    companion object {
        /** The orientation of the tag [value]; [NORMAL] for a value that EXIF does not define. */
        fun ofTagValue(value: Int): ExifOrientation = entries.getOrNull(value - 1) ?: NORMAL
    }
}
