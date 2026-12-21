package com.glyphdraft.engine.speech

import java.io.InputStream

/**
 * The whole frames of an MP3 one after another. Tags, other bytes between frames and a cut-off last frame are left out:
 * `javamp3` takes any pair of sync bytes for a frame and fails on a part of one. [input] supports mark and starts at
 * the first frame, whose header is [first].
 */
internal class Mp3FrameStream(private val input: InputStream, private val first: Mp3Header) : InputStream() {
    private var frame = ByteArray(0)
    private var taken = 0

    /** How far into [input] the last frame that was taken starts. */
    var framePosition = 0L
        private set
    private var position = 0L

    override fun read(): Int {
        if (!fill()) {
            return -1
        }

        return frame[taken++].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) {
            return 0
        }

        if (!fill()) {
            return -1
        }

        val count = minOf(len, frame.size - taken)
        frame.copyInto(b, off, taken, taken + count)
        taken += count

        return count
    }

    /** True when there is something to give, after taking the next frame if the last one is used up. */
    private fun fill(): Boolean {
        if (taken < frame.size) {
            return true
        }

        frame = nextFrame() ?: return false
        taken = 0

        return true
    }

    /** The next whole frame; null at the end. For a caller that wants frames instead of bytes. */
    fun nextFrame(): ByteArray? {
        while (true) {
            input.mark(Mp3Header.SIZE)
            val head = input.readNBytes(Mp3Header.SIZE)
            if (head.size < Mp3Header.SIZE) {
                return null
            }

            val header = Mp3Header.parse(head, 0)
            if (header == null || !header.matches(first)) {
                // Not a frame: look again one byte further on.
                input.reset()
                input.read()
                position++
                continue
            }

            val rest = input.readNBytes(header.frameBytes - Mp3Header.SIZE)
            if (rest.size < header.frameBytes - Mp3Header.SIZE) {
                return null
            }

            framePosition = position
            position += header.frameBytes
            return head + rest
        }
    }
}
