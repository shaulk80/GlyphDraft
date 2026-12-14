package com.glyphdraft.ui.state

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Settings
import kotlin.test.Test
import kotlin.test.assertEquals

private val models = OnlineModels(OnlineModel("model", "Model"))
private val alpha = OnlineReader("alpha", "Alpha", models, "https://example.test/terms", "data use")
private val beta = OnlineReader("beta", "Beta", models, "https://example.test/terms", "data use")

private val state =
    AppState(
        onlineReaders = listOf(alpha, beta),
        onlineTranslators = listOf("alpha", "beta").map { OnlineTranslator(it, it, models, "https://example.test/terms", "data use") },
        onlineRecognizers = listOf("beta", "gamma").map { OnlineRecognizer(it, it, "note", "https://example.test/terms", "data use") },
    )

class AppStateOnlineTest {
    @Test
    fun theKeyFieldOfAServiceIsAtTheFirstStepThatChoseIt() {
        // the chosen reader, recognizer and translator, the service, where its field is
        val cases =
            listOf(
                Case(Settings(), "beta", null),
                Case(Settings(onlineReader = "beta", onlineRecognizer = "beta", onlineTranslator = "beta"), "beta", OnlineStep.Reading),
                Case(Settings(onlineReader = "alpha", onlineRecognizer = "beta", onlineTranslator = "beta"), "beta", OnlineStep.Speech),
                Case(Settings(onlineReader = "alpha", onlineTranslator = "beta"), "beta", OnlineStep.Translation),
                Case(Settings(onlineReader = "alpha", onlineTranslator = "beta"), "gamma", null),
            )

        for ((settings, service, step) in cases) {
            assertEquals(step, state.copy(settings = settings).keyFieldStep(service), "$service with $settings")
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

    private data class Case(val settings: Settings, val service: String, val step: OnlineStep?)
}
