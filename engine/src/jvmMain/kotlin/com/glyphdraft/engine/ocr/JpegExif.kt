package com.glyphdraft.engine.ocr

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reads the one thing the desktop needs from the EXIF data of a JPEG, which ImageIO does not apply: the orientation.
 * Every offset comes from the file, so each is checked before it is read.
 */
internal object JpegExif {
    private const val MARKER_PREFIX = 0xFF
    private const val START_OF_IMAGE = 0xD8
    private const val START_OF_SCAN = 0xDA
    private const val APP1 = 0xE1
    private const val MARKER_BYTES = 2
    private const val LENGTH_BYTES = 2
    private const val TIFF_HEADER_BYTES = 8
    private const val DIRECTORY_OFFSET_AT = 4
    private const val COUNT_BYTES = 2
    private const val ENTRY_BYTES = 12
    private const val VALUE_AT = 8
    private const val ORIENTATION_TAG = 0x0112
    private val EXIF_HEADER = ByteBuffer.wrap(byteArrayOf('E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0))

    /** [ExifOrientation.NORMAL] when [file] is not a JPEG, says nothing about it, or its metadata is damaged. */
    fun orientationOf(file: ByteArray): ExifOrientation {
        val tiff = tiffOf(ByteBuffer.wrap(file)) ?: return ExifOrientation.NORMAL
        return orientationIn(tiff)
    }

    /** The TIFF structure inside the EXIF segment of a JPEG, or null when there is none before the image data. */
    private fun tiffOf(file: ByteBuffer): ByteBuffer? {
        if (!isMarker(file, 0) || unsignedByte(file, 1) != START_OF_IMAGE) {
            return null
        }

        var position = MARKER_BYTES
        while (isMarker(file, position) && position + MARKER_BYTES + LENGTH_BYTES <= file.limit()) {
            val marker = unsignedByte(file, position + 1)
            if (marker == START_OF_SCAN) {
                return null
            }

            // The length counts itself and the content, not the marker.
            val length = unsignedShort(file, position + MARKER_BYTES)
            val end = position + MARKER_BYTES + length
            if (length < LENGTH_BYTES || end > file.limit()) {
                return null
            }

            val content = position + MARKER_BYTES + LENGTH_BYTES
            if (marker == APP1 && isExif(file, content, end)) {
                val start = content + EXIF_HEADER.limit()
                return file.slice(start, end - start)
            }

            position = end
        }

        return null
    }

    private fun isMarker(file: ByteBuffer, position: Int): Boolean =
        position + MARKER_BYTES <= file.limit() && unsignedByte(file, position) == MARKER_PREFIX

    /** An APP1 segment can also hold XMP, so the header decides. */
    private fun isExif(file: ByteBuffer, content: Int, end: Int): Boolean =
        content + EXIF_HEADER.limit() <= end && file.slice(content, EXIF_HEADER.limit()) == EXIF_HEADER

    /** Looks the orientation up in the first directory of [tiff]. */
    private fun orientationIn(tiff: ByteBuffer): ExifOrientation {
        if (tiff.limit() < TIFF_HEADER_BYTES) {
            return ExifOrientation.NORMAL
        }

        tiff.order(if (tiff.get(0) == 'I'.code.toByte()) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN)
        val directory = tiff.getInt(DIRECTORY_OFFSET_AT)
        if (directory < 0 || directory > tiff.limit() - COUNT_BYTES) {
            return ExifOrientation.NORMAL
        }

        for (i in 0 until unsignedShort(tiff, directory)) {
            val entry = directory + COUNT_BYTES + ENTRY_BYTES * i
            if (entry > tiff.limit() - ENTRY_BYTES) {
                break
            }

            if (unsignedShort(tiff, entry) == ORIENTATION_TAG) {
                return ExifOrientation.ofTagValue(unsignedShort(tiff, entry + VALUE_AT))
            }
        }

        return ExifOrientation.NORMAL
    }

    private fun unsignedByte(buffer: ByteBuffer, position: Int): Int = buffer.get(position).toInt() and 0xFF

    private fun unsignedShort(buffer: ByteBuffer, position: Int): Int = buffer.getShort(position).toInt() and 0xFFFF
}
