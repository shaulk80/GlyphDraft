package com.glyphdraft.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.Translation
import com.glyphdraft.core.Translator
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.consent_your_text
import com.glyphdraft.ui.resources.translated_online
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.state.WorkTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals

private val translatorInfo = OnlineTranslator("fake", "Fake translator", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", ServiceFact.OpenAiGetsText)

private class PickedImage : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(ImageInput("scan.png", byteArrayOf(1, 2, 3)))
}

private class NothingSaved : TextSaver {
    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> = Outcome.Success(false)
}

private class ReadsEnglish : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        Outcome.Success(RecognitionResult("Good morning.", Language.English, detected = true))
}

private class PickedAudio : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> =
        Outcome.Success(AudioInput("talk.wav", 3_000_000) { Outcome.Failure("never opened") })
}

private class HearsEnglish : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> = Outcome.Success(RecognitionResult("See you tomorrow.", Language.English, detected = true))
}

private val speechPack =
    ModelPack(
        "speech-base", PackName.SmallerSpeech, Language.Supported.toSet(), 1, kind = PackKind.Speech,
        accuracy = Language.Supported.associateWith { Accuracy.Experimental },
    )

/** Answers like a service that translates every pair; counts its calls. */
private class FakeOnlineTranslator : Translator {
    var calls = 0

    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        calls++
        return Outcome.Success(Translation("[online ${to.code}] $text", from, to, listOf(from, to)))
    }
}

/** The way the owner clicks through online translation: choose it, pick a target the models cannot reach, agree once, see the marks. */
@OptIn(ExperimentalTestApi::class)
class OnlineTranslationClickThroughTest {
    private val online = FakeOnlineTranslator()
    private val packs = StubModelCatalog.defaultPacks() + speechPack
    private val catalog = StubModelCatalog(packs, packs.map { it.id }.toSet())
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ReadsEnglish(),
            // The device would not translate anything: it has no translation model.
            FakeOnlineTranslator(),
            PickedImage(),
            NothingSaved(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
            speech = SpeechInput(PickedAudio(), HearsEnglish()),
            onlineTranslation = OnlineTranslation(listOf(OnlineTranslationProvider(translatorInfo) { online })),
        )

    @Test
    fun chooseOnlineTranslationAgreeOnceAndSeeWhereEveryStepWent() =
        runComposeUiTest {
            setContent { App(controller, "test") }

            openSettings(SettingsPage.Translation)
            click(onlineLabel(translatorInfo.name))
            waitForText(leavesDeviceNote(OnlineStep.Translation, translatorInfo.name))
            onNodeWithText(keyUseLine(translatorInfo.name, KeyStatus.Missing)).assertExists()
            backHome()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            onNodeWithText("Sends the text to ${translatorInfo.name}").assertDoesNotExist()
            // Japanese is not a target of any model; the online translator takes it.
            chooseOption(NO_TRANSLATION_LABEL, "Japanese")
            waitForText("Sends the text to ${translatorInfo.name}")

            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText(consentTitle(translatorInfo.name))
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(consentTitle(translatorInfo.name))).fetchSemanticsNodes().isEmpty() }
            assertEquals(0, online.calls)
            onNodeWithText(READ_HERE_LINE).assertExists()

            click("Translate")
            waitForText(consentTitle(translatorInfo.name))
            click("Send")
            waitForText("[online ja] Good morning.")

            onNodeWithText(english(Res.string.translated_online, translatorInfo.name)).assertExists()
            openTab(WorkTab.Text)
            onNodeWithText(READ_HERE_LINE).assertExists()
            assertEquals(1, online.calls)

            // Agreed once: another translation sends without asking.
            openTab(WorkTab.Source)
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[online ja] Good morning.")
            onNodeWithText(consentTitle(translatorInfo.name)).assertDoesNotExist()
            assertEquals(2, online.calls)

            openSettings(SettingsPage.Translation)
            click(ON_DEVICE_LABEL)
            backHome()
            onNodeWithText(ON_DEVICE_LABEL).assertExists()
        }

    @Test
    fun theTextOfSpeechIsCoveredByTheAnswerForTheTextOfAnImage() =
        runComposeUiTest {
            setContent { App(controller, "test") }

            openSettings(SettingsPage.Translation)
            click(onlineLabel(translatorInfo.name))
            backHome()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            chooseOption(NO_TRANSLATION_LABEL, "Japanese")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText(consentTitle(translatorInfo.name))
            onNodeWithText(consentScope(translatorInfo.name, Res.string.consent_your_text)).assertExists()
            click("Send")
            waitForText("[online ja] Good morning.")
            openTab(WorkTab.Source)

            click(AUDIO_CHOICE)
            click(CHOOSE_AUDIO_LABEL)
            waitForText("talk.wav", substring = true)
            onNodeWithText("Sends the text to ${translatorInfo.name}").assertExists()

            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[online ja] See you tomorrow.")
            onNodeWithText(consentTitle(translatorInfo.name)).assertDoesNotExist()
            onNodeWithText(english(Res.string.translated_online, translatorInfo.name)).assertExists()
            openTab(WorkTab.Text)
            onNodeWithText(HEARD_HERE_LINE, substring = true).assertExists()
            assertEquals(2, online.calls)
        }

    @Test
    fun aTypedTextIsAskedForBeforeItGoesOnline() =
        runComposeUiTest {
            setContent { App(controller, "test") }
            openSettings(SettingsPage.Translation)
            click(onlineLabel(translatorInfo.name))
            backHome()

            openTab(WorkTab.Text)
            chooseOption(AUTO_DETECT_LABEL, "English")
            chooseOption(NO_TRANSLATION_LABEL, "Japanese")
            onNode(hasSetTextAction()).performTextInput("My own words.")
            waitForText("My own words.")
            click(TRANSLATE_LABEL)
            waitForText(consentTitle(translatorInfo.name))
            assertEquals(0, online.calls)

            click("Send")
            waitForText("[online ja] My own words.")
            assertEquals(1, online.calls)
        }
}
