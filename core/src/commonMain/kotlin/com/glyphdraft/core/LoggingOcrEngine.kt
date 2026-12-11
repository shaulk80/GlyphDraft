package com.glyphdraft.core

import kotlin.time.TimeSource

/**
 * Passes every call to [inner] and reports how it went to [log]: one line per recognition, with the file name, the
 * language, the number of characters and the time, and the message and cause of a failure. The text itself is never
 * logged. The app composition roots wrap their engines in this, so a failure that the user sees as a short notice is
 * also in the log file with its exception. [onlineReader] names the service and the model an online engine sends the image
 * to, so that the log says which images left the device.
 */
class LoggingOcrEngine(
    private val inner: OcrEngine,
    private val onlineReader: String? = null,
    private val log: (message: String, cause: Throwable?) -> Unit,
) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val started = TimeSource.Monotonic.markNow()
        val outcome = inner.recognize(image, languageHint, correct)
        val millis = started.elapsedNow().inWholeMilliseconds
        val route = onlineReader?.let { ", online with $it" }.orEmpty()
        val request = "'${image.name}' (language ${languageHint?.code ?: "not given"}$route)"
        when (outcome) {
            is Outcome.Success -> {
                val result = outcome.value
                log("Recognized $request: ${result.language.code}, detected=${result.detected}, ${result.text.length} characters, lowQuality=${result.lowQuality}${correctionOf(result)}, $millis ms", null)
            }
            is Outcome.Failure -> log("Recognition of $request failed after $millis ms: ${outcome.message}", outcome.cause)
        }

        return outcome
    }

    private fun correctionOf(result: RecognitionResult): String =
        when (val corrected = result.corrected) {
            null -> ""
            is Outcome.Success -> ", corrected text of ${corrected.value.text.length} characters"
            is Outcome.Failure -> ", no corrected text: ${corrected.message}"
        }
}
