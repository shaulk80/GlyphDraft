package com.glyphdraft.core.stub

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.flatMap
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Placeholder recognizer for tests and for the screens of M5: only looks whether the file has a first byte, pretends it
 * holds [steps] seconds of audio, reports one of them every [stepMillis] and returns fixed text.
 */
class StubSpeechRecognizer(
    private val stepMillis: Long = DEFAULT_STEP_MILLIS,
    private val steps: Int = DEFAULT_STEPS,
) : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        when (val first = firstRead(audio)) {
            is Outcome.Failure -> first
            is Outcome.Success -> {
                if (first.value == AudioContent.END) {
                    Outcome.Failure("The audio '${audio.name}' is empty.")
                } else {
                    Outcome.Success(listen(audio.name, languageHint, onProgress))
                }
            }
        }

    private fun firstRead(audio: AudioInput): Outcome<Int> =
        audio.open().flatMap { content -> content.use { it.read(0L, ByteArray(1), 0, 1) } }

    private suspend fun listen(name: String, languageHint: Language?, onProgress: (SpeechProgress) -> Unit): RecognitionResult {
        val total = steps.seconds
        for (step in 1..steps) {
            delay(stepMillis)
            onProgress(SpeechProgress(done = step.seconds, total = total))
        }

        return RecognitionResult(
            text = "Sample transcript of $name.\nThis is fixed output of the stub recognizer.",
            language = languageHint ?: DETECTED_LANGUAGE,
            detected = languageHint == null,
        )
    }

    companion object {
        const val DEFAULT_STEP_MILLIS = 100L
        const val DEFAULT_STEPS = 10
        val DETECTED_LANGUAGE: Language = Language.English
    }
}
