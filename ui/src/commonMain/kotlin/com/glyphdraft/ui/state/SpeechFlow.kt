package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SelectableSpeechRecognizer
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the app needs to take audio: the platform's [picker], and from the composition root the [recognizer] that hears on
 * the device and the [online] services the user can choose instead.
 */
class SpeechInput(
    val picker: AudioPicker,
    val recognizer: SpeechRecognizer,
    val online: OnlineRecognition = OnlineRecognition.None,
)

/**
 * The audio side of the [AppController], which owns the coroutine and the busy flag: choosing a file, and writing down
 * what it says while [AppState.speechProgress] shows how far that is.
 */
internal class SpeechFlow(
    private val state: MutableStateFlow<AppState>,
    private val speech: SpeechInput,
) {
    private val recognizer =
        SelectableSpeechRecognizer(speech.recognizer, speech.online.engines) { state.value.chosenRecognizer?.id }

    /** Takes the chosen file; a cancelled picker keeps the previous one. */
    suspend fun pick(): Outcome<Unit> =
        speech.picker.pick().map { audio ->
            if (audio != null) {
                state.update { it.copy(session = it.session.copy(audio = Source.Audio(audio))) }
            }
        }

    suspend fun recognize(audio: AudioInput): Outcome<RecognitionResult> {
        state.update { it.copy(speechProgress = null) }
        try {
            return recognizer.recognize(audio, state.value.language, state.value.settings.speechModel) { progress ->
                // The engine reports from its own thread, and may still do so after Cancel.
                state.update { if (it.activity == Activity.Recognizing) it.copy(speechProgress = progress) else it }
            }
        } finally {
            state.update { it.copy(speechProgress = null) }
        }
    }
}
