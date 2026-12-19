package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import fr.delthas.javamp3.Sound
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.SequenceInputStream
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
            layout(audio, content).flatMap { decode(audio.name, content, it) }

        /** Where the sound of the file is; a failure when it has none that can be read here. */
        fun layout(audio: AudioInput, content: AudioContent): Outcome<Mp3Layout> =
            reading(audio.name) {
                val layout = Mp3Layout.find(audio.sizeBytes) { streamFrom(content, it) }
                when {
                    layout == null -> damaged(audio.name, null)
                    !layout.first.version1 -> lowRate(audio.name, layout.first.sampleRate)
                    else -> Outcome.Success(layout)
                }
            }

        /** The sound from the frame at [position] of the file on, after the frames in [before]. */
        fun decode(
            name: String,
            content: AudioContent,
            layout: Mp3Layout,
            position: Long = layout.start,
            before: ByteArray = ByteArray(0),
        ): Outcome<PcmSource> =
            reading(name) {
                val frames = Mp3FrameStream(streamFrom(content, position), layout.first)
                val sound = Sound(SequenceInputStream(ByteArrayInputStream(before), frames))
                Outcome.Success(Mp3PcmSource(name, content, sound, layout.duration))
            }

        /** Tells [onFrame] the number of every frame and its place in the file. Success with how many there are. */
        fun forEachFrame(name: String, content: AudioContent, layout: Mp3Layout, onFrame: (Long, Long) -> Unit): Outcome<Long> =
            reading(name) {
                val frames = Mp3FrameStream(streamFrom(content, layout.start), layout.first)
                var count = 0L
                while (frames.nextFrame() != null) {
                    onFrame(count, layout.start + frames.framePosition)
                    count++
                }

                Outcome.Success(count)
            }

        private fun streamFrom(content: AudioContent, position: Long) = BufferedInputStream(ContentInputStream(content, position))

        /** A read that failed, and bytes that the library does not expect, are thrown by what [action] calls. */
        private fun <T> reading(name: String, action: () -> Outcome<T>): Outcome<T> =
            try {
                action()
            } catch (e: IOException) {
                damaged(name, e)
            } catch (e: RuntimeException) {
                damaged(name, e)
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
