package com.glyphdraft.engine.speech

import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Where the sound of an MP3 file starts ([start], in bytes), the header of its first frame and its length if known. */
internal class Mp3Layout(val start: Long, val first: Mp3Header, val duration: Duration?) {
    companion object {
        private const val ID3_HEADER_BYTES = 10
        private const val ID3_FOOTER_FLAG = 0x10
        private const val SEARCH_BYTES = 64 * 1024
        private const val INFO_FRAMES_FLAG = 1
        private const val INFO_NAME_BYTES = 4

        /**
         * Looks for the first frame, past the ID3v2 tags (which may hold a cover picture, whose bytes can look like sound).
         * [open] gives the file from a position on; [fileBytes] is its size, if known. Null when no frame is found.
         * May throw the IOException of the stream.
         */
        fun find(fileBytes: Long?, open: (Long) -> InputStream): Mp3Layout? {
            val tags = tagBytes(open)
            val window = open(tags).use { it.readNBytes(SEARCH_BYTES) }
            val at = window.indices.firstOrNull { startsStream(window, it) } ?: return null
            val first = Mp3Header.parse(window, at) ?: return null
            val start = tags + at

            return Mp3Layout(start, first, declaredDuration(window, at, first) ?: estimate(fileBytes, start, first))
        }

        /** The bytes that the ID3v2 tags at the start of the file take. */
        private fun tagBytes(open: (Long) -> InputStream): Long {
            var position = 0L
            while (true) {
                val header = open(position).use { it.readNBytes(ID3_HEADER_BYTES) }
                if (header.size < ID3_HEADER_BYTES || String(header, 0, 3, Charsets.ISO_8859_1) != "ID3") {
                    return position
                }

                // The size is four bytes of seven bits each and does not count the header and the footer.
                val size = (6..9).fold(0L) { total, index -> (total shl 7) or (header[index].toLong() and 0x7F) }
                val footer = if (header[5].toInt() and ID3_FOOTER_FLAG != 0) ID3_HEADER_BYTES else 0
                position += ID3_HEADER_BYTES + size + footer
            }
        }

        /** A frame header that another one follows (or the end of the file): sync bytes alone happen by chance. */
        private fun startsStream(window: ByteArray, at: Int): Boolean {
            val header = Mp3Header.parse(window, at) ?: return false
            val next = at + header.frameBytes
            if (window.size < SEARCH_BYTES && next == window.size) {
                return true
            }

            return Mp3Header.parse(window, next)?.matches(header) == true
        }

        /** The length from the Xing or Info block that most encoders put into the first frame. */
        private fun declaredDuration(window: ByteArray, at: Int, first: Mp3Header): Duration? {
            val info = at + first.infoOffset
            if (info + INFO_NAME_BYTES + 2 * Int.SIZE_BYTES > window.size) {
                return null
            }

            val name = String(window, info, INFO_NAME_BYTES, Charsets.ISO_8859_1)
            if (name != "Xing" && name != "Info") {
                return null
            }

            val fields = ByteBuffer.wrap(window, info + INFO_NAME_BYTES, 2 * Int.SIZE_BYTES)
            val flags = fields.getInt()
            val frames = fields.getInt()
            if (flags and INFO_FRAMES_FLAG == 0 || frames <= 0) {
                return null
            }

            return (frames.toDouble() * first.samplesPerFrame / first.sampleRate).seconds
        }

        /** The length from the size of the file, right when every frame has the bit rate of the first. */
        private fun estimate(fileBytes: Long?, start: Long, first: Mp3Header): Duration? {
            if (fileBytes == null || fileBytes <= start) {
                return null
            }

            return ((fileBytes - start) * 8.0 / first.bitsPerSecond).seconds
        }
    }
}
