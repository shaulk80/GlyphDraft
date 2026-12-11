package com.glyphdraft.core

import com.glyphdraft.core.stub.InMemoryApiKeyStore

/** An [OnlineReader] together with the engines that read with it, one for each of its models. */
class OnlineProvider(
    val reader: OnlineReader,
    engineOf: (OnlineModel) -> OcrEngine,
) {
    val engines: ModelEngines<OcrEngine> = ModelEngines(reader.models, engineOf)
}

/** The online reading an app offers: its providers, in the order the user sees them, and where their API keys are kept. */
class OnlineReading(
    val providers: List<OnlineProvider>,
    val keys: ApiKeyStore,
) {
    val readers: List<OnlineReader> get() = providers.map { it.reader }

    /** The engines of each reader, by its id. */
    val engines: Map<String, ModelEngines<OcrEngine>> get() = providers.associate { it.reader.id to it.engines }

    companion object {
        /** An app that reads on the device only. */
        val None: OnlineReading get() = OnlineReading(emptyList(), InMemoryApiKeyStore())
    }
}
