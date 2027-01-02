package com.glyphdraft.core

import kotlin.time.Duration
import kotlinx.coroutines.flow.StateFlow

/** Gets the sound of a recording while it goes on. */
fun interface SoundListener {
    /**
     * The next [samples]: mono, 16 000 a second, between -1 and 1. The array is the listener's to keep. Called from the
     * thread that records, so it must return at once.
     */
    fun hear(samples: FloatArray)
}

/**
 * Writes speech down while it is spoken, on the device (decisions 0076 and 0079). What it writes is a draft: the
 * recording is read again by a [SpeechRecognizer] afterwards.
 */
interface LiveSpeechRecognizer {
    /**
     * Listens from now on. The models are loaded meanwhile, and what is heard until then is not lost. [language] null
     * means "detect it"; [model] is the speech pack to hear with, as in [SpeechRecognizer.recognize]. A model that is not
     * installed shows as the [LiveSpeechState.problem]. The caller stops what it gets.
     */
    fun start(language: Language?, model: String? = null): LiveSpeech
}

/** Speech that is being written down. After a [LiveSpeechState.problem] it takes sound and does nothing with it. */
interface LiveSpeech : SoundListener {
    val state: StateFlow<LiveSpeechState>

    /** The language that is spoken, from the open segment on; what is finished stays as it is. */
    fun changeLanguage(language: Language)

    /**
     * Breaks the work off and releases the models; returns when that is done. What was heard and not written yet is
     * left out. The [state] stays as it was.
     */
    suspend fun stop()
}

/**
 * A stretch of speech from [start] until [end] of the recording. One that is not finished is the last of its text, and
 * still changes.
 */
data class LiveSegment(val start: Duration, val end: Duration, val text: String, val isFinished: Boolean)

/**
 * What a [LiveSpeech] has written. [text] is that of all [segments] put together, and the first [settledLength]
 * characters of it seldom change any more: they are finished, or two readings in a row agree on them.
 *
 * [language] is the one that is written, chosen or detected; null until enough was heard to tell. [model] is the speech
 * pack at work, null while it is being loaded. [tookSmallerModel] when the one asked for was too slow for this device.
 * [delay] is how long the oldest speech that is not in the text has waited, in whole seconds; [isFarBehind] when that is
 * much longer than usual. With a [problem] nothing more is written.
 */
data class LiveSpeechState(
    val segments: List<LiveSegment> = emptyList(),
    val text: String = "",
    val settledLength: Int = 0,
    val language: Language? = null,
    val model: String? = null,
    val tookSmallerModel: Boolean = false,
    val delay: Duration = Duration.ZERO,
    val isFarBehind: Boolean = false,
    val problem: Problem? = null,
)
