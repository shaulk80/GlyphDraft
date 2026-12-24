package com.glyphdraft.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.Translation
import com.glyphdraft.core.Translator
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.read_online_with_model
import com.glyphdraft.ui.resources.translated_online_with_model
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.WorkTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test

private val models =
    OnlineModels(
        OnlineModel("small", "Small model", ServiceFact.HaikuForReading),
        listOf(OnlineModel("big", "Big model", ServiceFact.OpusForReading)),
    )
private val reader = OnlineReader("fake", "Fake reader", models, "https://example.test/terms", ServiceFact.OpenAiGetsImage)
private val translator = OnlineTranslator("fake", "Fake translator", models, "https://example.test/terms", ServiceFact.OpenAiGetsText)

private class OnePickedImage : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(ImageInput("scan.png", byteArrayOf(1, 2, 3)))
}

private class SavesNothing : TextSaver {
    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> = Outcome.Success(false)
}

/** Reads like the engine of [model] and says that this model answered. */
private class ModelReads(private val model: OnlineModel) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        Outcome.Success(RecognitionResult("Good morning.", Language.English, detected = true, onlineModel = model.name))
}

private class ModelTranslates(private val model: OnlineModel) : Translator {
    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> =
        Outcome.Success(Translation("Guten Morgen.", from, to, listOf(from, to), onlineModels = listOf(model.name)))
}

/** The way the owner chooses the models: one on the page of each step in Settings, then sees in the tabs which ones worked. */
@OptIn(ExperimentalTestApi::class)
class ModelChoiceClickThroughTest {
    private val catalog = StubModelCatalog()
    private val settings =
        Settings(
            defaultTarget = Language.German,
            onlineReader = reader.id,
            onlineTranslator = translator.id,
            serviceConsents = setOf(reader.id, translator.id),
        )
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ModelReads(models.default),
            ModelTranslates(models.default),
            OnePickedImage(),
            SavesNothing(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(settings),
            online = OnlineReading(listOf(OnlineProvider(reader, ::ModelReads)), InMemoryApiKeyStore()),
            onlineTranslation = OnlineTranslation(listOf(OnlineTranslationProvider(translator, ::ModelTranslates))),
        )

    @Test
    fun chooseAModelForEachStepAndSeeInItsTabWhichOneWorked() =
        runComposeUiTest {
            setContent { App(controller, "test") }

            // Both steps offer the same two models; the bigger one is chosen for reading only.
            openSettings(SettingsPage.Translation)
            waitForText(TRANSLATION_MODEL_TITLE)
            click("← Back")
            click("Reading")
            waitForText(READING_MODEL_TITLE)
            onNode(hasText("Big model") and hasClickAction()).performScrollTo().performClick()
            backHome()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("Guten Morgen.")
            onNodeWithText(english(Res.string.translated_online_with_model, translator.name, "Small model")).assertExists()
            openTab(WorkTab.Text)
            onNodeWithText(english(Res.string.read_online_with_model, reader.name, "Big model")).assertExists()
        }
}
