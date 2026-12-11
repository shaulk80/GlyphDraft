package com.glyphdraft.core

/**
 * Reads on the device or with the online reader and the model that the user chose. [choice] is asked on every call and
 * gives them, or null for on-device reading. There is no fallback in either direction (decision 0022): an image
 * goes online only when that is chosen, and a failed online reading is reported as it is.
 */
class SelectableOcrEngine(
    private val onDevice: OcrEngine,
    /** The engines of each online reader, by its id. */
    private val online: Map<String, ModelEngines<OcrEngine>>,
    private val choice: suspend () -> OnlineChoice?,
) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val chosen = choice() ?: return onDevice.recognize(image, languageHint, correct)
        val engines = online[chosen.service] ?: return Outcome.Failure("The online reader \"${chosen.service}\" is not part of this version.")

        return engines.of(chosen.model).recognize(image, languageHint, correct)
    }
}
