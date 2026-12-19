package com.glyphdraft.engine.playback

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.Mp3Layout
import com.glyphdraft.engine.speech.Mp3PcmSource
import com.glyphdraft.engine.speech.PcmSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * Finds any place in an MP3 to the sample (decision 0059). The file is read through once for the places of its frames
 * ([marks] has every [MARK_STEP]th), because neither its size nor the table of an encoder says exactly where a second is.
 */
internal class Mp3Seeker private constructor(
    private val name: String,
    private val content: AudioContent,
    private val layout: Mp3Layout,
    private val marks: List<Long>,
    frames: Long,
) {
    private val samplesPerFrame = layout.first.samplesPerFrame

    val duration: Duration = (frames.toDouble() * samplesPerFrame / layout.first.sampleRate).seconds

    /**
     * A frame can use bits of frames before it and sounds together with the last one, so the decoder starts some frames
     * earlier and what it makes of them is left out.
     */
    fun from(position: Duration): Outcome<PcmSource> {
        val sample = (position.coerceIn(Duration.ZERO, duration).toDouble(DurationUnit.SECONDS) * layout.first.sampleRate).toLong()
        val mark = ((sample / samplesPerFrame - WARM_UP_FRAMES) / MARK_STEP).toInt().coerceIn(0, marks.lastIndex)
        val skipped = (sample - mark.toLong() * MARK_STEP * samplesPerFrame).toInt()
        if (mark == 0) {
            return Mp3PcmSource.decode(name, content, layout).map { SkippingSource(it, skipped) }
        }

        // The decoder fails when the bits of earlier frames are missing; a silent frame in front stands in for them.
        return Mp3PcmSource
            .decode(name, content, layout, marks[mark], layout.first.silentFrame())
            .map { SkippingSource(it, samplesPerFrame + skipped) }
    }

    companion object {
        /** The bits can lie 511 bytes back, which is nine of the smallest frames; one more for the sound they share. */
        private const val WARM_UP_FRAMES = 10
        private const val MARK_STEP = 16

        fun open(audio: AudioInput, content: AudioContent): Outcome<Mp3Seeker> =
            Mp3PcmSource.layout(audio, content).flatMap { layout ->
                val marks = mutableListOf<Long>()
                Mp3PcmSource
                    .forEachFrame(audio.name, content, layout) { index, position ->
                        if (index % MARK_STEP == 0L) {
                            marks += position
                        }
                    }.map { frames -> Mp3Seeker(audio.name, content, layout, marks, frames) }
            }
    }
}
