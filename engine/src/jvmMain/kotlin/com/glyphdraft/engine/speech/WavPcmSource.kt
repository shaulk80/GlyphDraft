package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.io.BufferedInputStream
import java.io.IOException
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/** A WAV file through `javax.sound`, which converts its encoding (8 to 32 bit, float, A-law, u-law) to 16 bit. */
internal class WavPcmSource private constructor(
    private val name: String,
    private val content: AudioContent,
    private val pcm: AudioInputStream,
    override val duration: Duration?,
) : PcmSource {
    private val buffer = ByteArray(BLOCK_FRAMES * pcm.format.frameSize)

    override fun read(): Outcome<PcmBlock?> {
        val count =
            try {
                pcm.read(buffer)
            } catch (e: IOException) {
                return Outcome.Failure(FileProblem.Unreadable(name, e.detail), e)
            }

        if (count <= 0) {
            return Outcome.Success(null)
        }

        val format = pcm.format

        return Outcome.Success(PcmBlock(pcm16ToFloats(buffer, count), format.sampleRate.toInt(), format.channels))
    }

    override fun close() {
        content.close()
    }

    companion object {
        private const val BLOCK_FRAMES = 8192
        private const val BITS = 16

        /** The sound of the file, [from] a place in it on. The [duration] stays that of the whole file. */
        fun open(name: String, content: AudioContent, from: Duration = Duration.ZERO): Outcome<PcmSource> =
            try {
                val file = AudioSystem.getAudioInputStream(BufferedInputStream(ContentInputStream(content)))
                val declared = file.format
                val duration = durationOf(file)
                skip(file, from)
                val target = AudioFormat(declared.sampleRate, BITS, declared.channels, true, false)
                val pcm = AudioSystem.getAudioInputStream(target, file)

                Outcome.Success(WavPcmSource(name, content, pcm, duration))
            } catch (e: UnsupportedAudioFileException) {
                Outcome.Failure(AudioProblem.WavUnreadable(name), e)
            } catch (e: IOException) {
                Outcome.Failure(FileProblem.Unreadable(name, e.detail), e)
            } catch (e: IllegalArgumentException) {
                // No conversion to 16 bit exists for the encoding of the file.
                Outcome.Failure(AudioProblem.WavEncoding(name), e)
            }

        private fun skip(file: AudioInputStream, from: Duration) {
            val frames = (from.toDouble(DurationUnit.SECONDS) * file.format.frameRate).toLong()
            var left = frames * file.format.frameSize
            while (left > 0) {
                val skipped = file.skip(left)
                if (skipped <= 0) {
                    return
                }

                left -= skipped
            }
        }

        private fun durationOf(file: AudioInputStream): Duration? {
            val rate = file.format.frameRate
            if (file.frameLength < 0 || rate <= 0) {
                return null
            }

            return (file.frameLength / rate.toDouble()).seconds
        }
    }
}
