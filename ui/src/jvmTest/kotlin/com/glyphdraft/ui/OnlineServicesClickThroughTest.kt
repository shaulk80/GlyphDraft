package com.glyphdraft.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test

private fun readerOf(id: String, name: String, note: String = "", conditions: List<String> = emptyList()) =
    OnlineReader(id, name, OnlineModels(OnlineModel("$id-model", "$name model")), "https://example.test/$id", "The image goes to $name.", note, conditions)

private fun translatorOf(id: String, name: String, note: String = "", conditions: List<String> = emptyList()) =
    OnlineTranslator(id, name, OnlineModels(OnlineModel("$id-text", "$name text")), "https://example.test/$id", "The text goes to $name.", note, conditions)

private val alphaReader = readerOf("alpha", "Alpha")
private val betaReader = readerOf("beta", "Beta", "Beta costs a little.", listOf("Beta is for adults."))
private val alphaTranslator = translatorOf("alpha", "Alpha")
private val betaTranslator = translatorOf("beta", "Beta", "Beta text costs a little.", listOf("Beta is for adults only."))

private class PicksNothingAtAll : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(null)
}

private class SavesNowhere : TextSaver {
    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> = Outcome.Success(false)
}

/** Settings with two services for reading and translating: each service has one key, so one key field. */
@OptIn(ExperimentalTestApi::class)
class OnlineServicesClickThroughTest {
    private val catalog = StubModelCatalog()
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            StubOcrEngine(latencyMillis = 0),
            StubTranslator(latencyMillis = 0),
            PicksNothingAtAll(),
            SavesNowhere(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
            OnlineReading(
                listOf(alphaReader, betaReader).map { reader -> OnlineProvider(reader) { StubOcrEngine(latencyMillis = 0) } },
                InMemoryApiKeyStore(),
            ),
            onlineTranslation =
                OnlineTranslation(
                    listOf(alphaTranslator, betaTranslator).map { translator ->
                        OnlineTranslationProvider(translator) { StubTranslator(latencyMillis = 0) }
                    },
                ),
        )

    @Test
    fun theKeyOfAServiceIsEnteredAtTheFirstStepThatChoseIt() =
        runComposeUiTest {
            setContent { App(controller, "test") }
            click("Settings")

            choose(onlineLabel(alphaReader))
            choose(onlineTranslationLabel(alphaTranslator))
            waitForText(keyElsewhereLine(KeyStatus.Missing, OnlineStep.Reading, below = false))
            assertKeyFields(alphaReader, 1)

            // Another service for translating: its terms and its own field.
            choose(onlineTranslationLabel(betaTranslator))
            waitForText(betaTranslator.dataUse)
            onNodeWithText(betaTranslator.note).assertExists()
            onNodeWithText(betaTranslator.conditions.single()).assertExists()
            onNodeWithText("Model: beta-text").assertExists()
            assertKeyFields(betaReader, 1)
            onNodeWithText(betaReader.keyed().fieldLabel).performScrollTo().performTextInput("secret-key")
            onNode(hasText("Save key") and isEnabled()).performScrollTo().performClick()
            waitForText(keyLine(KeyStatus.Stored, TRANSLATION_ONLINE_USE))

            // The same service for reading too: the field moves up, and translating says where it is.
            choose(onlineLabel(betaReader))
            waitForText(betaReader.dataUse)
            onNodeWithText(betaReader.conditions.single()).assertExists()
            waitForText(keyElsewhereLine(KeyStatus.Stored, OnlineStep.Reading, below = false))
            assertKeyFields(betaReader, 1)
        }

    /** The options of a section are pushed below the edge by the terms of the one above, so it is scrolled to first. */
    private fun ComposeUiTest.choose(option: String) {
        onNode(hasText(option) and hasClickAction()).performScrollTo().performClick()
    }

    private fun ComposeUiTest.assertKeyFields(reader: OnlineReader, count: Int) {
        onAllNodes(hasText(reader.keyed().fieldLabel)).assertCountEquals(count)
    }
}
