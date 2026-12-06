package com.glyphdraft.core

import kotlin.time.Duration

/** How far a recognition of speech has come: [done] of the [total] audio, which is null while the length is not known. */
data class SpeechProgress(val done: Duration, val total: Duration?) {
    /** Between 0 and 1, or null while the total is unknown. */
    val fraction: Double?
        get() {
            if (total == null || total <= Duration.ZERO) {
                return null
            }

            return (done / total).coerceIn(0.0, 1.0)
        }
}

/** Turns speech into text. Implementations are chosen in the composition root; the UI only sees this interface. */
interface SpeechRecognizer {
    /**
     * Writes down what is said in [audio]. [languageHint] null means "detect the language"; the result then has
     * `detected = true`. [onProgress] is told how much of the audio is done (it may be called from any thread).
     * A model that is not installed, a format that cannot be read, a damaged file and similar expected problems come
     * back as [Outcome.Failure] with a message for the user. Audio without speech succeeds with an empty text.
     * [model] is the id of the speech pack to hear with ([Settings.speechModel]); null, or one that is not installed,
     * means the most accurate installed one.
     * The call is cancellable and does its heavy work off the calling thread.
     */
    suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String? = null,
        onProgress: (SpeechProgress) -> Unit = {},
    ): Outcome<RecognitionResult>
}
