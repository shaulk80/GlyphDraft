package com.glyphdraft.core

/**
 * One online service that can translate text, as the user gets to know it (decision 0045). The [id] is that of the
 * [OnlineReader] of the same service when there is one, so the API key in the [ApiKeyStore] serves both. The consent is
 * not shared: agreeing to send images is not agreeing to send text.
 */
data class OnlineTranslator(
    /** Kept in the settings and with the key, so it never changes. */
    val id: String,
    val name: String,
    /** The models that can translate, as the user chooses between them. */
    val models: OnlineModels,
    val termsUrl: String,
    /** What happens to a text that is sent there, for the user to read before the first translation. */
    val dataUse: String,
    /** What the user should know when choosing it, the price first; empty when its models say it. */
    val note: String = "",
    /** The conditions of the service; shown in Settings and before the first translation. */
    val conditions: List<String> = emptyList(),
)

/** An [OnlineTranslator] together with the [Translator]s that translate with it, one for each of its models. */
class OnlineTranslationProvider(
    val translator: OnlineTranslator,
    engineOf: (OnlineModel) -> Translator,
) {
    val engines: ModelEngines<Translator> = ModelEngines(translator.models, engineOf)
}

/** The online translation an app offers: its providers, in the order the user sees them. The keys are those of [OnlineReading]. */
class OnlineTranslation(
    val providers: List<OnlineTranslationProvider>,
) {
    val translators: List<OnlineTranslator> get() = providers.map { it.translator }

    /** The engines of each translator, by its id. */
    val engines: Map<String, ModelEngines<Translator>> get() = providers.associate { it.translator.id to it.engines }

    companion object {
        /** An app that translates on the device only. */
        val None: OnlineTranslation get() = OnlineTranslation(emptyList())
    }
}
