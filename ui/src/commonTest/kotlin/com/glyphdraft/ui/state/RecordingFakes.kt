package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioRecorder
import com.glyphdraft.core.AudioSaver
import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeech
import com.glyphdraft.core.LiveSpeechRecognizer
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.RecordingState
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.core.SoundListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A microphone whose time passes only when the test says so. Every recording it made is in [recordings]. */
internal class FakeAudioRecorder : AudioRecorder {
    var checked: Outcome<Unit> = Outcome.Success(Unit)
    var startProblem: RecordingProblem? = null
    var stopProblem: RecordingProblem? = null
    val recordings = ArrayList<Recording>()
    val deleted = ArrayList<String>()
    var running: MutableStateFlow<RecordingState>? = null
        private set
    var listener: SoundListener? = null
        private set

    override suspend fun check(): Outcome<Unit> = checked

    override suspend fun start(name: String, listener: SoundListener?): Outcome<RunningRecording> {
        startProblem?.let { return Outcome.Failure(it) }
        val sound = MutableStateFlow(RecordingState("Headset"))
        running = sound
        this.listener = listener
        return Outcome.Success(
            object : RunningRecording {
                override val state = sound

                override suspend fun stop(): Outcome<Recording> {
                    running = null
                    return stopProblem?.let { Outcome.Failure(it) } ?: Outcome.Success(recorded(name, sound.value.duration))
                }
            },
        )
    }

    private fun recorded(name: String, duration: Duration): Recording {
        val audio = AudioInput(name, 1_000) { Outcome.Failure("the fake recorder opens nothing") }
        val recording =
            Recording(audio, duration) {
                deleted += name
                Outcome.Success(Unit)
            }
        recordings += recording
        return recording
    }

    fun pass(change: (RecordingState) -> RecordingState = { it.copy(duration = it.duration + 1.seconds) }) {
        running?.update(change)
    }
}

/** Writes what the test says. While [gate] is set, it does not let go of its models. */
internal class FakeLiveRecognizer : LiveSpeechRecognizer {
    var starts = 0
    var stops = 0
    var model: String? = null
    val languages = ArrayList<Language?>()
    var gate: CompletableDeferred<Unit>? = null
    private var written = MutableStateFlow(LiveSpeechState())

    override fun start(language: Language?, model: String?): LiveSpeech {
        starts++
        this.model = model
        languages += language
        val state = MutableStateFlow(LiveSpeechState(language = language))
        written = state
        return object : LiveSpeech {
            override val state = state

            override fun hear(samples: FloatArray) = Unit

            override fun changeLanguage(language: Language) {
                languages += language
                state.update { it.copy(language = language) }
            }

            override suspend fun stop() {
                gate?.await()
                stops++
            }
        }
    }

    fun write(text: String, language: Language? = written.value.language, settled: Int = text.length) =
        change { it.copy(text = text, language = language, settledLength = settled) }

    fun change(change: (LiveSpeechState) -> LiveSpeechState) = written.update(change)
}

internal class FakeAudioSaver(var outcome: Outcome<Boolean> = Outcome.Success(true)) : AudioSaver {
    val saved = ArrayList<String>()

    override suspend fun save(suggestedName: String, audio: AudioInput): Outcome<Boolean> {
        saved += suggestedName
        return outcome
    }
}
