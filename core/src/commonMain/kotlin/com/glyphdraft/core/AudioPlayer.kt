package com.glyphdraft.core

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * Plays the chosen audio file, so that the text can be checked against it. Each platform has its own implementation.
 * The calls return at once and what comes of them shows in [state]; call them from one thread.
 */
interface AudioPlayer : AutoCloseable {
    val state: StateFlow<PlayerState>

    /** Opens [audio] at its start, without playing it; the file before it is closed. Does nothing when it is open already. */
    fun load(audio: AudioInput)

    /** Plays on from the [PlayerState.position]. At the end of the file the player stops and goes back to the start. */
    fun play()

    fun pause()

    /** Goes to [position], or to the nearest one the file has; goes on playing when it was playing. */
    fun seekTo(position: Duration)
}

/**
 * What an [AudioPlayer] does with [audio], the file that was loaded last. [duration] is null while it is not known.
 * With a [problem] the file cannot be played; when it [isReady] all the same, playing may work at the next try.
 */
data class PlayerState(
    val audio: AudioInput? = null,
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val position: Duration = Duration.ZERO,
    val duration: Duration? = null,
    val problem: Problem? = null,
)
