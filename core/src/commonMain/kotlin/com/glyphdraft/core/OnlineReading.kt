package com.glyphdraft.core

import com.glyphdraft.core.stub.InMemoryApiKeyStore

/** An [OnlineReader] together with the engine that reads with it. */
class OnlineProvider(
    val reader: OnlineReader,
    val engine: OcrEngine,
)

/** The online reading an app offers: its providers, in the order the user sees them, and where their API keys are kept. */
class OnlineReading(
    val providers: List<OnlineProvider>,
    val keys: ApiKeyStore,
) {
    val readers: List<OnlineReader> get() = providers.map { it.reader }

    /** The engine of each reader, by its id. */
    val engines: Map<String, OcrEngine> get() = providers.associate { it.reader.id to it.engine }

    companion object {
        /** An app that reads on the device only. */
        val None: OnlineReading get() = OnlineReading(emptyList(), InMemoryApiKeyStore())
    }
}
