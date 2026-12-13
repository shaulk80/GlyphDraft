package com.glyphdraft.core

import kotlin.time.TimeSource

/**
 * The speech twin of [LoggingOcrEngine]: passes every call to [inner] and reports one line per recognition to [log],
 * with the file name, the language, the number of characters and the time, and the message and cause of a failure.
 * What was said is never logged. [onlineService] names the service an online recognizer sends the audio to, so that the
 * log says which audio left the device.
 */
class LoggingSpeechRecognizer(
    private val inner: SpeechRecognizer,
    private val onlineService: String? = null,
    private val log: (message: String, cause: Throwable?) -> Unit,
) : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        val started = TimeSource.Monotonic.markNow()
        val outcome = inner.recognize(audio, languageHint, model, onProgress)
        val millis = started.elapsedNow().inWholeMilliseconds
        val route = onlineService?.let { ", online with $it" }.orEmpty()
        val request = "'${audio.name}' (language ${languageHint?.code ?: "not given"}$route)"
        when (outcome) {
            is Outcome.Success -> {
                val result = outcome.value
                log("Heard $request: ${result.language.code}, detected=${result.detected}, ${result.text.length} characters, $millis ms", null)
            }
            is Outcome.Failure -> log("Recognition of $request failed after $millis ms: ${outcome.message}", outcome.cause)
        }

        return outcome
    }
}
