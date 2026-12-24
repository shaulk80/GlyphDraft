package com.glyphdraft.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.PlayerState
import com.glyphdraft.core.Problem
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The step of the buttons beside "Play". */
internal val SoundStep = 10.seconds

/**
 * The [player] of the host as the screens see it. What changes many times a second, the place in the file, is told apart
 * from the rest, so that only what shows it is drawn again.
 */
@Stable
internal class SoundState(private val player: AudioPlayer?) {
    private var now by mutableStateOf(PlayerState())

    /** The file that can be played; null while there is none, or while it is opened. */
    private val ready by derivedStateOf { now.audio.takeIf { now.isReady } }

    /** False when the host cannot play audio: there is nothing to show then. */
    val canShow: Boolean get() = player != null

    val isPlaying by derivedStateOf { now.isPlaying }
    val duration by derivedStateOf { now.duration }
    val problem by derivedStateOf { now.problem }
    val position: Duration get() = now.position

    /** Takes over what the player reports, as long as the caller runs. */
    suspend fun follow() {
        player?.state?.collect { now = it }
    }

    /** [audio] is the file whose player is on the screen. Without one nothing sounds: there would be no way to stop it. */
    fun show(audio: AudioInput?) {
        if (audio == null) {
            player?.pause()
        } else {
            player?.load(audio)
        }
    }

    fun canPlay(audio: AudioInput?): Boolean = audio != null && ready === audio

    /** Why [audio] cannot be played, when it cannot be opened. */
    fun refusalOf(audio: AudioInput): Problem? = problem.takeIf { now.audio === audio && !now.isReady }

    fun playOrPause() {
        if (isPlaying) {
            player?.pause()
        } else {
            player?.play()
        }
    }

    fun seekTo(position: Duration) {
        val target = position.coerceIn(Duration.ZERO, duration ?: Duration.INFINITE)
        // Shown at once, so that a second step counts from here even when the player has not answered yet.
        now = now.copy(position = target)
        player?.seekTo(target)
    }

    fun moveBy(step: Duration) {
        seekTo(position + step)
    }
}
