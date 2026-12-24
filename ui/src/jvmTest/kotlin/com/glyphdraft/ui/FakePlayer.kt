package com.glyphdraft.ui

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.PlayerState
import com.glyphdraft.core.Problem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A player of files of 125 seconds, whose time passes only when the test says so. With a [refusal] it opens none. */
internal class FakePlayer(private val refusal: String? = null) : AudioPlayer {
    override val state = MutableStateFlow(PlayerState())
    val loaded = mutableListOf<String>()

    override fun load(audio: AudioInput) {
        if (state.value.audio === audio) {
            return
        }

        loaded += audio.name
        state.value = PlayerState(audio, isReady = refusal == null, duration = 125.seconds.takeIf { refusal == null }, problem = refusal?.let(Problem::Other))
    }

    override fun play() {
        state.update { if (it.isReady) it.copy(isPlaying = true, problem = null) else it }
    }

    override fun pause() {
        state.update { it.copy(isPlaying = false) }
    }

    override fun seekTo(position: Duration) {
        state.update { it.copy(position = position) }
    }

    override fun close() = Unit
}
