package com.glyphdraft.engine.playback

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PlayerState
import com.glyphdraft.core.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [AudioPlayer] for Windows and Linux: WAV and MP3, as far as `JvmAudioDecoder` reads them, through `javax.sound`.
 * One coroutine does everything with the file and the sound output, so the calls only tell it what is wanted.
 */
class JvmAudioPlayer internal constructor(
    private val output: SoundOutput,
    dispatcher: CoroutineDispatcher,
    private val log: (String, Throwable?) -> Unit,
) : AudioPlayer {
    constructor(log: (String, Throwable?) -> Unit) : this(JavaSoundOutput(), Dispatchers.IO, log)

    private sealed interface Wish {
        class Load(val audio: AudioInput) : Wish

        class Seek(val position: Duration) : Wish

        data object Play : Wish

        data object Pause : Wish
    }

    private val wishes = Channel<Wish>(Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutableState = MutableStateFlow(PlayerState())
    private var file: SoundFile? = null

    /** Null while nothing plays: a pause keeps the place, not the sound output. */
    private var run: PlaybackRun? = null

    override val state: StateFlow<PlayerState> = mutableState.asStateFlow()

    init {
        scope.launch {
            try {
                work()
            } finally {
                endRun()
                file?.close()
            }
        }
    }

    override fun load(audio: AudioInput) {
        wishes.trySend(Wish.Load(audio))
    }

    override fun play() {
        wishes.trySend(Wish.Play)
    }

    override fun pause() {
        wishes.trySend(Wish.Pause)
    }

    override fun seekTo(position: Duration) {
        wishes.trySend(Wish.Seek(position))
    }

    override fun close() {
        scope.cancel()
    }

    private suspend fun work() {
        while (true) {
            val wish = if (run == null) wishes.receive() else nextWishOrTick()
            when (wish) {
                is Wish.Load -> open(wish.audio)
                is Wish.Seek -> seek(wish.position)
                Wish.Play -> startRun()
                Wish.Pause -> pauseRun()
                null -> Unit
            }
            run?.let(::playOn)
        }
    }

    /** Null when it is time to look after the sound output again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun nextWishOrTick(): Wish? =
        select {
            wishes.onReceive { it }
            onTimeout(TICK) { null }
        }

    private fun open(audio: AudioInput) {
        if (state.value.audio === audio) {
            return
        }

        endRun()
        file?.close()
        file = null
        mutableState.value = PlayerState(audio)
        when (val opened = SoundFile.open(audio)) {
            is Outcome.Success -> {
                file = opened.value
                mutableState.update { it.copy(isReady = true, duration = opened.value.duration) }
            }
            is Outcome.Failure -> report(opened)
        }
    }

    private fun startRun() {
        val sound = file
        if (sound == null || run != null) {
            return
        }

        val from = state.value.position
        when (val started = sound.from(from).map { PlaybackRun(it, output, from) }) {
            is Outcome.Success -> {
                run = started.value
                mutableState.update { it.copy(isPlaying = true, problem = null) }
            }
            is Outcome.Failure -> report(started)
        }
    }

    private fun pauseRun() {
        val heard = run?.position ?: return
        endRun()
        mutableState.update { it.copy(isPlaying = false, position = heard) }
    }

    private fun seek(position: Duration) {
        if (file == null) {
            return
        }

        val wasPlaying = run != null
        endRun()
        mutableState.update { it.copy(position = position.coerceIn(Duration.ZERO, it.duration ?: Duration.INFINITE)) }
        if (wasPlaying) {
            startRun()
        }
    }

    private fun playOn(current: PlaybackRun) {
        when (val more = current.advance()) {
            is Outcome.Failure -> {
                pauseRun()
                report(more)
            }
            is Outcome.Success ->
                if (more.value) {
                    show(current.position)
                } else {
                    endRun()
                    mutableState.update { it.copy(isPlaying = false, position = Duration.ZERO) }
                }
        }
    }

    /** Not every tick: the screen is drawn again for each change. */
    private fun show(position: Duration) {
        if (position - state.value.position >= SHOWN_STEP) {
            mutableState.update { it.copy(position = position) }
        }
    }

    private fun endRun() {
        run?.close()
        run = null
    }

    private fun report(failure: Outcome.Failure) {
        log("cannot play ${state.value.audio?.name}: ${failure.message}", failure.cause)
        mutableState.update { it.copy(isPlaying = false, problem = failure.message) }
    }

    private companion object {
        /** Well below what the sound output holds. */
        val TICK = 50.milliseconds
        val SHOWN_STEP = 100.milliseconds
    }
}
