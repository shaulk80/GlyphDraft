package com.glyphdraft.engine.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PlayerState
import com.glyphdraft.engine.speech.ContentDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [AudioPlayer] for Android: the platform's `MediaPlayer`, which plays and seeks in every format that the device reads.
 * It pauses when another app takes the sound and when the headphones are pulled out. Everything runs on the main thread,
 * where `MediaPlayer` answers.
 */
class AndroidAudioPlayer(context: Context, private val log: (String, Throwable?) -> Unit) : AudioPlayer {
    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(PlayerState())
    private val focus = SoundFocus(this.context, ::pause)
    private var opened: OpenedSound? = null
    private var ticking: Job? = null

    override val state: StateFlow<PlayerState> = mutableState.asStateFlow()

    override fun load(audio: AudioInput) {
        if (state.value.audio === audio) {
            return
        }

        release()
        mutableState.value = PlayerState(audio)
        scope.launch {
            val content = withContext(Dispatchers.IO) { audio.open() }
            val isWanted = state.value.audio === audio
            when (content) {
                is Outcome.Failure -> if (isWanted) report(content)
                // When another file was chosen meanwhile, this one is closed again.
                is Outcome.Success -> if (isWanted) prepare(audio, content.value) else content.value.close()
            }
        }
    }

    override fun play() {
        val player = readyPlayer() ?: return
        if (!focus.take()) {
            report(Outcome.Failure("Another app is using the sound. Try again when it is done."))
            return
        }

        player.start()
        mutableState.update { it.copy(isPlaying = true, problem = null) }
        ticking?.cancel()
        ticking =
            scope.launch {
                while (true) {
                    delay(TICK)
                    mutableState.update { it.copy(position = player.currentPosition.milliseconds) }
                }
            }
    }

    override fun pause() {
        val player = readyPlayer() ?: return
        if (!state.value.isPlaying) {
            return
        }

        player.pause()
        stopped(player.currentPosition.milliseconds)
    }

    override fun seekTo(position: Duration) {
        val player = readyPlayer() ?: return
        val target = position.coerceIn(Duration.ZERO, state.value.duration ?: Duration.INFINITE)
        player.seekTo(target.inWholeMilliseconds, MediaPlayer.SEEK_CLOSEST)
        mutableState.update { it.copy(position = target) }
    }

    override fun close() {
        release()
        scope.cancel()
    }

    /** Null while a file is being opened and when it cannot be played: `MediaPlayer` takes no other call then. */
    private fun readyPlayer(): MediaPlayer? = opened?.player?.takeIf { state.value.isReady }

    private fun prepare(audio: AudioInput, content: AudioContent) {
        val player = MediaPlayer()
        opened = OpenedSound(player, content)
        player.setAudioAttributes(SoundFocus.attributes)
        player.setOnPreparedListener {
            // MediaPlayer answers -1 when the file does not tell its length.
            val length = it.duration.takeIf { millis -> millis > 0 }?.milliseconds
            mutableState.update { state -> state.copy(isReady = true, duration = length) }
        }
        player.setOnCompletionListener {
            it.seekTo(0)
            stopped(Duration.ZERO)
        }
        player.setOnErrorListener { _, what, extra ->
            unplayable(audio, null, "error $what, $extra")
            true
        }
        try {
            player.setDataSource(ContentDataSource(content, audio.sizeBytes))
            player.prepareAsync()
        } catch (e: IOException) {
            unplayable(audio, e)
        } catch (e: IllegalStateException) {
            unplayable(audio, e)
        } catch (e: IllegalArgumentException) {
            unplayable(audio, e)
        }
    }

    private fun stopped(position: Duration) {
        ticking?.cancel()
        focus.giveBack()
        mutableState.update { it.copy(isPlaying = false, position = position) }
    }

    /** After an error the `MediaPlayer` is of no more use. */
    private fun unplayable(audio: AudioInput, cause: Throwable?, details: String = "") {
        release()
        mutableState.update { it.copy(isReady = false) }
        report(Outcome.Failure("\"${audio.name}\" cannot be played on this device.", cause), details)
    }

    private fun report(failure: Outcome.Failure, details: String = "") {
        log("cannot play ${state.value.audio?.name}: ${failure.message} $details".trim(), failure.cause)
        mutableState.update { it.copy(isPlaying = false, problem = failure.problem) }
    }

    private fun release() {
        ticking?.cancel()
        focus.giveBack()
        opened?.close()
        opened = null
    }

    private class OpenedSound(val player: MediaPlayer, private val content: AudioContent) : AutoCloseable {
        override fun close() {
            player.release()
            content.close()
        }
    }

    private companion object {
        val TICK = 100.milliseconds
    }
}

/** The right to make sound, which Android gives to one app at a time. [onLost] is called when it is taken away. */
private class SoundFocus(private val context: Context, private val onLost: () -> Unit) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val request =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            // Speech is not made quieter under another sound but paused, so that no word is missed.
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { change ->
                if (change < 0) {
                    onLost()
                }
            }.build()

    /** The sound would go on from the loudspeaker. */
    private val unplugged =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                onLost()
            }
        }
    private var isHeld = false

    /** False when another app keeps the sound, as a phone call does. */
    fun take(): Boolean {
        if (isHeld) {
            return true
        }

        isHeld = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (isHeld) {
            context.registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        }
        return isHeld
    }

    fun giveBack() {
        if (!isHeld) {
            return
        }

        isHeld = false
        manager.abandonAudioFocusRequest(request)
        context.unregisterReceiver(unplugged)
    }

    companion object {
        val attributes: AudioAttributes =
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
    }
}
