package com.glyphdraft.engine.playback

import com.glyphdraft.core.Outcome
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine

/** Where the sound goes: the loudspeaker, or a test. */
internal fun interface SoundOutput {
    /** Opens a line for little-endian 16 bit samples and starts it; the caller closes it. */
    fun open(sampleRate: Int, channels: Int): Outcome<SoundLine>
}

/** An open way to the loudspeaker. Only [drain] waits. */
internal interface SoundLine : AutoCloseable {
    /** How much of the sound was heard, in samples of one channel. */
    val framesPlayed: Long

    /** Takes as much of [sound] from [offset] on as there is room for, and returns the number of bytes. */
    fun write(sound: ByteArray, offset: Int): Int

    /** Waits until everything that was written is heard. */
    fun drain()
}

/** The output that the system has chosen at the time a line is opened. */
internal class JavaSoundOutput : SoundOutput {
    override fun open(sampleRate: Int, channels: Int): Outcome<SoundLine> {
        val format = AudioFormat(sampleRate.toFloat(), Short.SIZE_BITS, channels, true, false)
        return try {
            val line = AudioSystem.getSourceDataLine(format)
            line.open(format, sampleRate / LINES_PER_SECOND * format.frameSize)
            line.start()
            Outcome.Success(JavaSoundLine(line))
        } catch (e: LineUnavailableException) {
            Outcome.Failure("The sound output of this computer is not free. Close the app that uses it and try again.", e)
        } catch (e: IllegalArgumentException) {
            // What javax.sound answers when there is no device at all, or none for this format.
            Outcome.Failure("This computer has no sound output that can play this file.", e)
        }
    }

    private companion object {
        /** The line holds a third of a second: enough to play on while a recognition keeps the processor busy. */
        const val LINES_PER_SECOND = 3
    }
}

private class JavaSoundLine(private val line: SourceDataLine) : SoundLine {
    override val framesPlayed: Long
        get() = line.longFramePosition

    override fun write(sound: ByteArray, offset: Int): Int {
        // More than there is room for would block, and with it a pause.
        val room = minOf(line.available(), sound.size - offset)
        return line.write(sound, offset, room - room % line.format.frameSize)
    }

    override fun drain() {
        line.drain()
    }

    override fun close() {
        line.stop()
        line.close()
    }
}
