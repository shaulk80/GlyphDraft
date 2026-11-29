package com.glyphdraft.engine.ocr

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

/** JPEG bytes with hand-built EXIF data, as a camera writes them. */
internal object ExifJpeg {
    const val ORIENTATION_TAG = 0x0112
    private const val MAKE_TAG = 0x010F
    private const val SHORT_TYPE = 3
    private const val ENTRY_BYTES = 12
    private const val TIFF_HEADER_BYTES = 8
    private const val START_OF_IMAGE_BYTES = 2

    fun jpeg(image: BufferedImage): ByteArray {
        val bytes = ByteArrayOutputStream()
        ImageIO.write(image, "jpg", bytes)
        return bytes.toByteArray()
    }

    /** [jpeg] with [segment] right after the start-of-image marker. */
    fun withSegment(jpeg: ByteArray, segment: ByteArray): ByteArray =
        jpeg.copyOfRange(0, START_OF_IMAGE_BYTES) + segment + jpeg.copyOfRange(START_OF_IMAGE_BYTES, jpeg.size)

    /** An APP1 segment whose first TIFF directory holds a camera make and then [tag] with [value]. */
    fun exifSegment(value: Int, order: ByteOrder = ByteOrder.BIG_ENDIAN, tag: Int = ORIENTATION_TAG): ByteArray {
        val entries = listOf(MAKE_TAG to 0, tag to value)
        val tiff = ByteBuffer.allocate(TIFF_HEADER_BYTES + 2 + ENTRY_BYTES * entries.size + 4).order(order)
        val orderMark = if (order == ByteOrder.LITTLE_ENDIAN) "II" else "MM"
        tiff.put(orderMark.toByteArray()).putShort(42).putInt(TIFF_HEADER_BYTES).putShort(entries.size.toShort())
        for ((id, number) in entries) {
            tiff.putShort(id.toShort()).putShort(SHORT_TYPE.toShort()).putInt(1).putShort(number.toShort()).putShort(0)
        }

        return segment(APP1, "Exif".toByteArray() + byteArrayOf(0, 0) + tiff.array())
    }

    fun segment(marker: Int, content: ByteArray): ByteArray {
        val length = content.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (length shr 8).toByte(), length.toByte()) + content
    }

    const val APP1 = 0xE1
}
