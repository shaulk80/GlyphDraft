package com.glyphdraft.ui.state

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import kotlin.test.Test
import kotlin.test.assertEquals

private val models = OnlineModels(OnlineModel("model", "Model"))
private val alpha = OnlineReader("alpha", "Alpha", models, "https://example.test/terms", ServiceFact.OpenAiGetsImage)
private val beta = OnlineReader("beta", "Beta", models, "https://example.test/terms", ServiceFact.OpenAiGetsImage)

private val state =
    AppState(
        onlineReaders = listOf(alpha, beta),
        onlineTranslators = listOf("alpha", "beta").map { OnlineTranslator(it, it, models, "https://example.test/terms", ServiceFact.OpenAiGetsText) },
        onlineRecognizers = listOf("beta", "gamma").map { OnlineRecognizer(it, it, ServiceFact.OpenAiSpeechPrice, "https://example.test/terms", ServiceFact.OpenAiGetsAudio) },
    )

class AppStateOnlineTest {
    @Test
    fun aServiceOfSeveralStepsIsListedOnceAndTellsWhichStepsItDoes() {
        assertEquals(listOf("alpha", "beta", "gamma"), state.onlineServices.map { it.id })

        val mixed = Settings(onlineReader = "alpha", onlineRecognizer = "beta", onlineTranslator = "beta")
        // the settings, the service, the steps that go to it
        val cases =
            listOf(
                Case(Settings(), "beta", emptyList()),
                Case(Settings(onlineReader = "beta", onlineRecognizer = "beta", onlineTranslator = "beta"), "beta", OnlineStep.entries),
                Case(mixed, "alpha", listOf(OnlineStep.Reading)),
                Case(mixed, "beta", listOf(OnlineStep.Speech, OnlineStep.Translation)),
                Case(mixed, "gamma", emptyList()),
            )

        for ((settings, service, steps) in cases) {
            assertEquals(steps, state.copy(settings = settings).stepsOf(service), "$service with $settings")
        }
    }

    @Test
    fun theHintOffersTheFirstReaderWithAStoredKey() {
        // the known keys, the reader that the hint offers
        val cases =
            listOf(
                emptyMap<String, KeyStatus>() to alpha,
                mapOf("alpha" to KeyStatus.Missing, "beta" to KeyStatus.Missing) to alpha,
                mapOf("alpha" to KeyStatus.Stored, "beta" to KeyStatus.Stored) to alpha,
                mapOf("alpha" to KeyStatus.Missing, "beta" to KeyStatus.Stored) to beta,
                mapOf("alpha" to KeyStatus.Unreadable, "beta" to KeyStatus.Stored) to beta,
            )

        for ((keys, reader) in cases) {
            assertEquals(reader, state.copy(keys = keys).hintReader, "$keys")
        }
    }

    private data class Case(val settings: Settings, val service: String, val steps: List<OnlineStep>)
}
