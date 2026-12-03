package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import fr.delthas.javamp3.Sound
import java.io.BufferedInputStream
import java.io.IOException
import kotlin.time.Duration

/**
 * An MP3 file through `javamp3`, which reads MPEG-1 only (32, 44.1 and 48 kHz): a file with a lower rate is refused,
 * as the library would turn it into noise.
 */
internal class Mp3PcmSource private constructor(
    private val name: String,
    private val content: AudioContent,
    private val sound: Sound,
    override val duration: Duration?,
) : PcmSource {
    private val buffer = ByteArray(BLOCK_BYTES)

    override fun read(): Outcome<PcmBlock?> {
        val count =
            try {
                sound.read(buffer)
            } catch (e: IOException) {
                return damaged(name, e)
            } catch (e: RuntimeException) {
                // The library answers bytes it does not expect with an index or state exception.
                return damaged(name, e)
            }

        if (count < 0) {
            return Outcome.Success(null)
        }

        val channels = if (sound.isStereo) 2 else 1

        return Outcome.Success(PcmBlock(pcm16ToFloats(buffer, count), sound.samplingFrequency, channels))
    }

    override fun close() {
        content.close()
    }

    companion object {
        /** One frame of stereo sound. */
        private const val BLOCK_BYTES = 4608

        fun open(audio: AudioInput, content: AudioContent): Outcome<PcmSource> =
            try {
                val from = { position: Long -> BufferedInputStream(ContentInputStream(content, position)) }
                val layout = Mp3Layout.find(audio.sizeBytes, from)
                when {
                    layout == null -> damaged(audio.name, null)
                    !layout.first.version1 -> lowRate(audio.name, layout.first.sampleRate)
                    else -> {
                        val sound = Sound(Mp3FrameStream(from(layout.start), layout.first))
                        Outcome.Success(Mp3PcmSource(audio.name, content, sound, layout.duration))
                    }
                }
            } catch (e: IOException) {
                damaged(audio.name, e)
            } catch (e: RuntimeException) {
                damaged(audio.name, e)
            }

        private fun damaged(name: String, cause: Throwable?): Outcome.Failure =
            Outcome.Failure("\"$name\" could not be read as an MP3 file; it may be damaged.", cause)

        private fun lowRate(name: String, sampleRate: Int): Outcome.Failure =
            Outcome.Failure(
                "\"$name\" is an MP3 file at $sampleRate Hz. On a computer this app reads MP3 files at 32000 Hz and " +
                    "above only: convert the file to WAV first.",
            )
    }
}
