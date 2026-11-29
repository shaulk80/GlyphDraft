package com.glyphdraft.core

/**
 * Reads on the device or with the online reader that the user chose. [chosenReader] is asked on every call and gives the
 * [OnlineReader.id], or null for on-device reading. There is no fallback in either direction (decision 0022): an image
 * goes online only when that is chosen, and a failed online reading is reported as it is.
 */
class SelectableOcrEngine(
    private val onDevice: OcrEngine,
    /** The engine of each online reader, by its id. */
    private val online: Map<String, OcrEngine>,
    private val chosenReader: suspend () -> String?,
) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val id = chosenReader() ?: return onDevice.recognize(image, languageHint, correct)
        val engine = online[id] ?: return Outcome.Failure("The online reader \"$id\" is not part of this version.")

        return engine.recognize(image, languageHint, correct)
    }
}
