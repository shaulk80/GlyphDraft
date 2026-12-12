package com.glyphdraft.core

/**
 * Hears on the device or with the online recognizer that the user chose. [choice] is asked on every call and gives its
 * id, or null for recognition on the device. There is no fallback in either direction, as in [SelectableOcrEngine]:
 * audio goes online only when that is chosen, and a failed online recognition is reported as it is.
 */
class SelectableSpeechRecognizer(
    private val onDevice: SpeechRecognizer,
    /** The engine of each online recognizer, by its id. */
    private val online: Map<String, SpeechRecognizer>,
    private val choice: suspend () -> String?,
) : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        val id = choice() ?: return onDevice.recognize(audio, languageHint, model, onProgress)
        val recognizer = online[id] ?: return Outcome.Failure("The online speech service \"$id\" is not part of this version.")

        // [model] is a speech pack of the device, which means nothing to a service.
        return recognizer.recognize(audio, languageHint, null, onProgress)
    }
}
