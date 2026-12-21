package com.glyphdraft.engine.playback

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.AudioFileKind
import com.glyphdraft.engine.speech.PcmBlock
import com.glyphdraft.engine.speech.PcmSource
import com.glyphdraft.engine.speech.WavPcmSource
import kotlin.time.Duration

/** An opened WAV or MP3 file whose sound can be read from any place. Calls block. */
internal class SoundFile private constructor(
    private val content: AudioContent,
    val duration: Duration?,
    private val reader: (Duration) -> Outcome<PcmSource>,
) : AutoCloseable {
    /** The sound from [position] on. One at a time: a new one takes the place of the last. */
    fun from(position: Duration): Outcome<PcmSource> = reader(position)

    override fun close() {
        content.close()
    }

    companion object {
        fun open(audio: AudioInput): Outcome<SoundFile> =
            audio.open().flatMap { content ->
                val opened = open(audio, content, LentContent(content))
                if (opened is Outcome.Failure) {
                    content.close()
                }

                opened
            }

        private fun open(audio: AudioInput, content: AudioContent, lent: AudioContent): Outcome<SoundFile> =
            AudioFileKind.readable(audio.name, content).flatMap { kind ->
                if (kind == AudioFileKind.Mp3) {
                    Mp3Seeker.open(audio, lent).map { SoundFile(content, it.duration, it::from) }
                } else {
                    WavPcmSource.open(audio.name, lent).map { start ->
                        SoundFile(content, start.duration) { WavPcmSource.open(audio.name, lent, it) }
                    }
                }
            }
    }
}

/** The file as a source gets it, which closes what it reads: the next source needs it open. */
private class LentContent(private val content: AudioContent) : AudioContent by content {
    override fun close() = Unit
}

/** [source] without its first [skipped] samples of each channel. */
internal class SkippingSource(private val source: PcmSource, private var skipped: Int) : PcmSource by source {
    override fun read(): Outcome<PcmBlock?> {
        while (true) {
            val block =
                when (val read = source.read()) {
                    is Outcome.Failure -> return read
                    is Outcome.Success -> read.value
                }
            if (block == null || skipped == 0) {
                return Outcome.Success(block)
            }

            val here = minOf(skipped, block.samples.size / block.channels)
            skipped -= here
            val rest = block.samples.copyOfRange(here * block.channels, block.samples.size)
            if (rest.isNotEmpty()) {
                return Outcome.Success(PcmBlock(rest, block.sampleRate, block.channels))
            }
        }
    }
}
