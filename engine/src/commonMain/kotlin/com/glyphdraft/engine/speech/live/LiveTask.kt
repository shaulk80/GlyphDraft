package com.glyphdraft.engine.speech.live

import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A number of frames of [SpeechChunk.FRAME] samples as time. */
internal fun timeOf(frames: Int): Duration = (frames.toDouble() * SpeechChunk.FRAME / AudioSamples.SAMPLE_RATE).seconds

/** The frames in this time. */
internal val Duration.frames: Int get() = (inWholeMilliseconds * AudioSamples.SAMPLE_RATE / 1000 / SpeechChunk.FRAME).toInt()

/** Something to do with the open window, which is the sound from frame [from] on until frame [to]. */
internal data class LiveTask(
    val from: Int,
    val to: Int,
    /** What is to be read; null when the text stays as it is. */
    val chunk: SpeechChunk?,
    /** The text is final after this, and the next task is about another window. */
    val finishes: Boolean,
    val afterPause: Boolean,
    /** The window ends with a phrase, so it is worth reading again when too little comes of it. */
    val isWholePhrase: Boolean = false,
    /** What was left over is read right after this; until then the screen stays, so that no words leave it in between. */
    val isFollowed: Boolean = false,
    /** The window was never read to its end, because the recognizer is too far behind. */
    val isGivenUp: Boolean = false,
)
