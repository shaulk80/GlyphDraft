package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecordingProblem
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.TargetDataLine

/** The microphone that the system has as its default at the time it is opened, through `javax.sound`. */
class JavaSoundInput(private val system: MicrophoneSettings) : SoundInput {
    override fun check(): Outcome<Unit> {
        if (system.isBlocked()) {
            return Outcome.Failure(RecordingProblem.MicrophoneBlocked)
        }

        // The rate does not matter here: a system that has a microphone converts its sound.
        if (!AudioSystem.isLineSupported(DataLine.Info(TargetDataLine::class.java, formatAt(USUAL_RATE)))) {
            return Outcome.Failure(RecordingProblem.NoMicrophone)
        }

        return Outcome.Success(Unit)
    }

    override fun open(sampleRate: Int): Outcome<OpenMicrophone> {
        val format = formatAt(sampleRate)
        return try {
            val line = AudioSystem.getTargetDataLine(format)
            line.open(format, sampleRate * format.frameSize * SECONDS_HELD)
            line.start()
            Outcome.Success(JavaMicrophone(line, system.defaultName()))
        } catch (e: LineUnavailableException) {
            Outcome.Failure(RecordingProblem.MicrophoneTaken, e)
        } catch (e: IllegalArgumentException) {
            // What javax.sound answers when there is no device at all, or none for this format.
            Outcome.Failure(RecordingProblem.NoMicrophone, e)
        }
    }

    private fun formatAt(sampleRate: Int) = AudioFormat(sampleRate.toFloat(), Short.SIZE_BITS, 1, true, false)

    private companion object {
        const val USUAL_RATE = 16_000

        /** So long may the computer be too busy to fetch the sound before any of it is lost. */
        const val SECONDS_HELD = 2
    }
}

private class JavaMicrophone(private val line: TargetDataLine, override val name: String?) : OpenMicrophone {
    override fun read(buffer: ByteArray): Int {
        // Asking for more than there is would wait, for ever when the microphone is unplugged.
        val ready = minOf(line.available(), buffer.size)
        return line.read(buffer, 0, ready - ready % line.format.frameSize)
    }

    override fun close() {
        line.stop()
        line.close()
    }
}
