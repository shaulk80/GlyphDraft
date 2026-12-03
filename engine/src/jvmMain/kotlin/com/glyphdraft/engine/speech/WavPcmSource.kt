package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.Outcome
import java.io.BufferedInputStream
import java.io.IOException
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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
                return Outcome.Failure("\"$name\" could not be read.", e)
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

        fun open(name: String, content: AudioContent): Outcome<PcmSource> =
            try {
                val file = AudioSystem.getAudioInputStream(BufferedInputStream(ContentInputStream(content)))
                val declared = file.format
                val target = AudioFormat(declared.sampleRate, BITS, declared.channels, true, false)
                val pcm = AudioSystem.getAudioInputStream(target, file)

                Outcome.Success(WavPcmSource(name, content, pcm, durationOf(file)))
            } catch (e: UnsupportedAudioFileException) {
                Outcome.Failure("\"$name\" is damaged or is a WAV file this app cannot read.", e)
            } catch (e: IOException) {
                Outcome.Failure("\"$name\" could not be read.", e)
            } catch (e: IllegalArgumentException) {
                // No conversion to 16 bit exists for the encoding of the file.
                Outcome.Failure("\"$name\" uses a WAV encoding this app cannot read. Save it as 16 bit PCM first.", e)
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
