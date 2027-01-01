package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.detail
import com.glyphdraft.engine.speech.WAV_HEADER_SIZE
import com.glyphdraft.engine.speech.wavHeader
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Writes a mono 16 bit WAV file piece by piece. The header holds the length, so it is written again by [finish]; its
 * place is taken from the start on, so that a recording can be finished on a full disk.
 */
internal class WavFileWriter private constructor(
    private val channel: FileChannel,
    private val sampleRate: Int,
) : AutoCloseable {
    /** The bytes of sound that are in the file, without a piece that was not written to its end. */
    var dataSize = 0
        private set

    /** Appends the first [length] bytes of [sound]. */
    fun write(sound: ByteArray, length: Int): Outcome<Unit> {
        if (length > Int.MAX_VALUE - WAV_HEADER_SIZE - dataSize) {
            return Outcome.Failure(RecordingProblem.NotWritten("a WAV file cannot be longer"))
        }

        return writing {
            channel.writeAt(WAV_HEADER_SIZE + dataSize.toLong(), sound, length)
            dataSize += length
        }
    }

    /** Completes the file and closes it. Half a piece, which a full disk leaves, is cut off. */
    fun finish(): Outcome<Unit> =
        writing {
            channel.use {
                it.truncate(WAV_HEADER_SIZE + dataSize.toLong())
                it.writeAt(0, wavHeader(dataSize, sampleRate), WAV_HEADER_SIZE)
            }
        }

    /** Closes the file as it is, for one that is given up. */
    override fun close() {
        channel.close()
    }

    companion object {
        fun open(path: Path, sampleRate: Int): Outcome<WavFileWriter> =
            writing {
                val channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE)
                channel.writeAt(0, wavHeader(0, sampleRate), WAV_HEADER_SIZE)
                WavFileWriter(channel, sampleRate)
            }

        private fun <T> writing(action: () -> T): Outcome<T> =
            try {
                Outcome.Success(action())
            } catch (e: IOException) {
                Outcome.Failure(RecordingProblem.NotWritten(e.detail), e)
            }

        private fun FileChannel.writeAt(position: Long, bytes: ByteArray, length: Int) {
            val buffer = ByteBuffer.wrap(bytes, 0, length)
            while (buffer.hasRemaining()) {
                write(buffer, position + buffer.position())
            }
        }
    }
}
