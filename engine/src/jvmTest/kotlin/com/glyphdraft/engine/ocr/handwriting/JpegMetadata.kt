package com.glyphdraft.engine.ocr.handwriting

/** Checks that a fixture image is public-safe: a phone photo records where and when it was taken. */
internal object JpegMetadata {
    private const val START_OF_IMAGE = 0xD8
    private const val START_OF_SCAN = 0xDA
    private const val END_OF_IMAGE = 0xD9
    private const val COMMENT = 0xFE

    /** APP1 to APP15; APP0 is the JFIF header. */
    private val METADATA_SEGMENTS = 0xE1..0xEF

    /**
     * True when [file] starts as a JPEG, has no application segment besides JFIF (EXIF, XMP and the like) and no comment
     * before the image data, and nothing follows its end (phones append further pictures or video there).
     */
    fun isOneJpegWithoutMetadata(file: ByteArray): Boolean {
        fun byteAt(index: Int): Int = file.getOrNull(index)?.toInt()?.and(0xFF) ?: -1

        if (byteAt(0) != 0xFF || byteAt(1) != START_OF_IMAGE) {
            return false
        }

        var position = 2
        while (byteAt(position) == 0xFF && byteAt(position + 1) != START_OF_SCAN) {
            val marker = byteAt(position + 1)
            if (marker in METADATA_SEGMENTS || marker == COMMENT) {
                return false
            }

            position += 2 + (byteAt(position + 2) shl 8) + byteAt(position + 3)
        }

        val end = (position until file.size - 1).firstOrNull { byteAt(it) == 0xFF && byteAt(it + 1) == END_OF_IMAGE }
        return end == file.size - 2
    }
}
