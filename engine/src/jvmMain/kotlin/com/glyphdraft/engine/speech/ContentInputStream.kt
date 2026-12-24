package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.io.IOException
import java.io.InputStream

/** An [AudioContent] read from [position] to the end, for the Java decoders, which take a stream. */
internal class ContentInputStream(private val content: AudioContent, private var position: Long = 0) : InputStream() {
    override fun read(): Int {
        val one = ByteArray(1)
        if (read(one, 0, 1) < 0) {
            return -1
        }

        return one[0].toInt() and 0xFF
    }

    /** Goes on without reading what lies between, so a jump far into a long file takes no time. */
    override fun skip(n: Long): Long {
        val skipped = n.coerceAtLeast(0)
        position += skipped
        return skipped
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) {
            return 0
        }

        return when (val read = content.read(position, b, off, len)) {
            // The contract of InputStream: a failed read is thrown. Every caller turns it back into an Outcome.
            is Outcome.Failure -> throw IOException(read.cause?.detail ?: read.message, read.cause)
            is Outcome.Success -> {
                if (read.value > 0) {
                    position += read.value
                }

                read.value
            }
        }
    }
}
