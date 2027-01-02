package com.glyphdraft.core

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/** Records what the microphone of the system hears into a temporary file. The app modules choose the implementation. */
interface AudioRecorder {
    /**
     * Whether a recording could start now, without opening the microphone: for asking before the user is asked anything
     * else. A failure holds a [RecordingProblem].
     */
    suspend fun check(): Outcome<Unit>

    /**
     * Starts to record into a file called [name] (with its extension). One recording at a time. The [listener] gets what
     * is in the file, piece by piece, right after it was written.
     */
    suspend fun start(name: String, listener: SoundListener? = null): Outcome<RunningRecording>
}

/** A recording that goes on until it is stopped, or until its [RecordingState.end]. */
interface RunningRecording {
    val state: StateFlow<RecordingState>

    /** Ends the recording and gives what was recorded, also after it ended by itself. A later call gives the same again. */
    suspend fun stop(): Outcome<Recording>
}

/**
 * What a [RunningRecording] does. [microphone] is the name that the system has for it, null when it does not tell.
 * [loudness] is that of the last moment, from 0 (nothing) to 1. [isSilent] when no sound has come for a while, which a
 * pause between two sentences does not do: a microphone that works always hears something.
 * With an [end] the recording has stopped by itself; what came before it is kept and waits for [RunningRecording.stop].
 */
data class RecordingState(
    val microphone: String?,
    val duration: Duration = Duration.ZERO,
    val loudness: Float = 0f,
    val isSilent: Boolean = false,
    val end: RecordingProblem? = null,
)

/** A finished recording. Its file is temporary: [delete] it when nobody needs it any more; the next start of the app does too. */
class Recording(
    val audio: AudioInput,
    val duration: Duration,
    private val remover: () -> Outcome<Unit>,
) {
    /** Blocks, so it belongs off the main thread. */
    fun delete(): Outcome<Unit> = remover()
}
