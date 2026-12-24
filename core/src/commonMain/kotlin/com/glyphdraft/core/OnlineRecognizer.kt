package com.glyphdraft.core

/**
 * One online service that can write down speech, as the user gets to know it (decision 0050). It has one model, so there
 * is nothing to choose apart from the service. The [id] is one per vendor, so that the API key in the [ApiKeyStore] and the
 * user's consent count for every step of the same vendor.
 */
data class OnlineRecognizer(
    /** Kept in the settings and with the key, so it never changes. */
    val id: String,
    val name: String,
    /** What the user should know when choosing it, the price first. */
    val note: ServiceFact,
    val termsUrl: String,
    /** What happens to the audio that is sent there, for the user to read before the first upload. */
    val dataUse: ServiceFact,
    /** The conditions and limits of the service; shown with [note] in Settings and before the first upload. */
    val conditions: List<ServiceFact> = emptyList(),
)

/** An [OnlineRecognizer] together with the [SpeechRecognizer] that hears with it. */
class OnlineRecognitionProvider(
    val recognizer: OnlineRecognizer,
    val engine: SpeechRecognizer,
)

/** The online speech recognition an app offers: its providers, in the order the user sees them. The keys are those of [OnlineReading]. */
class OnlineRecognition(
    val providers: List<OnlineRecognitionProvider>,
) {
    val recognizers: List<OnlineRecognizer> get() = providers.map { it.recognizer }

    /** The engine of each recognizer, by its id. */
    val engines: Map<String, SpeechRecognizer> get() = providers.associate { it.recognizer.id to it.engine }

    companion object {
        /** An app that hears on the device only. */
        val None: OnlineRecognition get() = OnlineRecognition(emptyList())
    }
}
