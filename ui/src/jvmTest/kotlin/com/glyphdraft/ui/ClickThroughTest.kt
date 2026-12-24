package com.glyphdraft.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubLanguageDetector
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.install_and_read_again
import com.glyphdraft.ui.resources.read_with_service
import com.glyphdraft.ui.resources.read_with_service_note
import com.glyphdraft.ui.resources.text_of_other_file
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineStep
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.core.ThemeMode
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** How far inside the edge of a letter the mouse is put, in pixels. */
private const val EDGE = 1f

private class FakePicker(var outcome: Outcome<ImageInput?>) : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = outcome
}

private class FakeSaver : TextSaver {
    var savedName: String? = null
    var savedText: String? = null

    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> {
        savedName = suggestedName
        savedText = text
        return Outcome.Success(true)
    }
}

private class FixedEngine(var result: RecognitionResult) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        Outcome.Success(result)
}

/** Reads a sentence with a mistake and, when asked to correct, also gives [corrected]. */
private class CorrectingEngine(var corrected: Outcome<PageText>) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val result = RecognitionResult("I has a dog.", Language.English, detected = true, corrected = corrected.takeIf { correct })
        return Outcome.Success(result)
    }
}

/** Stays in a step that cannot be interrupted, like a native call, until [release] is called. */
private class StuckEngine : OcrEngine {
    private val release = CompletableDeferred<Unit>()

    fun release() {
        release.complete(Unit)
    }

    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        withContext(NonCancellable) { release.await() }
        coroutineContext.ensureActive()
        return Outcome.Success(RecognitionResult("never shown", Language.English, detected = true))
    }
}

private class FixedAudioPicker(private val audio: AudioInput) : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> = Outcome.Success(audio)
}

/** Reports a first piece of progress and then waits until [finish] is called. */
private class SteppingRecognizer : SpeechRecognizer {
    private val finished = CompletableDeferred<Unit>()

    fun finish() {
        finished.complete(Unit)
    }

    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        onProgress(SpeechProgress(done = 12.seconds, total = 65.seconds))
        finished.await()
        return Outcome.Success(RecognitionResult("good morning", Language.English, detected = true))
    }
}

private const val MB = 1024L * 1024L

private fun modelOf(from: Language, to: Language, megabytes: Long, experimental: Boolean = false): ModelPack =
    ModelPack("mt-${from.code}-${to.code}", "${from.displayName} to ${to.displayName}", emptySet(), megabytes * MB, TranslationDirection(from, to), experimental)

private val englishToGerman = modelOf(Language.English, Language.German, 100)
private val englishToRussian = modelOf(Language.English, Language.Russian, 110)
private val russianToHebrew = modelOf(Language.Russian, Language.Hebrew, 144, experimental = true)

/** The reading packs plus three translation models; only English to German is installed. */
private fun translatingCatalog(): StubModelCatalog {
    val reading = StubModelCatalog.defaultPacks()
    return StubModelCatalog(reading + listOf(englishToGerman, englishToRussian, russianToHebrew), reading.map { it.id }.toSet() + englishToGerman.id)
}

/** In-memory clipboard so the test never touches the system clipboard (there may be no display on CI). */
@OptIn(ExperimentalComposeUiApi::class)
private class FakeClipboard : Clipboard {
    var entry: ClipEntry? = null

    @Suppress("OVERRIDE_DEPRECATION")
    override val nativeClipboard = java.awt.datatransfer.Clipboard("test")

    override suspend fun getClipEntry(): ClipEntry? = entry

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        entry = clipEntry
    }

    fun text(): String? {
        val transferable = entry?.nativeClipEntry as? Transferable
        return transferable?.getTransferData(DataFlavor.stringFlavor) as? String
    }
}

/** Drives the real screens with fake platform parts and the stub engine, the way the owner clicks through them. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ClickThroughTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val image = ImageInput("scan.png", byteArrayOf(1, 2, 3))
    private val picker = FakePicker(Outcome.Success(image))
    private val saver = FakeSaver()
    private val clipboard = FakeClipboard()
    private val catalog = StubModelCatalog()
    private val controller =
        AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore())

    private fun ComposeUiTest.showApp(shown: AppController = controller) {
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                App(shown, "test")
            }
        }
    }

    @Test
    fun pickChooseLanguageRecognizeCopySaveAndGoBack() =
        runComposeUiTest {
            showApp()
            onNodeWithText(NO_IMAGE_HINT).assertExists()
            onNodeWithText(RECOGNIZE_LABEL).assertIsNotEnabled()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            onNodeWithText(RECOGNIZE_LABEL).assertIsEnabled()

            chooseOption(AUTO_DETECT_LABEL, "Russian")
            click(RECOGNIZE_LABEL)
            waitForText("Russian, chosen")
            onNodeWithText("Sample text from scan.png.", substring = true).assertExists()

            click("Copy")
            waitForText("Copied to the clipboard.")
            assertNotNull(clipboard.entry)
            assertEquals("Sample text from scan.png.\nThis is fixed output of the stub engine; real recognition arrives in M2.", clipboard.text())

            click(SHORT_SAVE_LABEL)
            waitForText("Saved.")
            assertEquals("scan.txt", saver.savedName)
            assertEquals(clipboard.text(), saver.savedText)

            openTab(WorkTab.Source)
            waitForText("scan.png (3 bytes)")
            onNodeWithText(RECOGNIZE_LABEL).assertIsEnabled()
        }

    @Test
    fun theTabsKeepTheTextAndTheTranslationAfterAnotherFileWasChosen() =
        runComposeUiTest {
            showApp(translatingController())
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            chooseOption(NO_TRANSLATION_LABEL, "German")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[de] Sample text from scan.png.", substring = true)

            openTab(WorkTab.Source)
            picker.outcome = Outcome.Success(ImageInput("other.png", byteArrayOf(1, 2)))
            click(CHOOSE_IMAGE_LABEL)
            waitForText("other.png (2 bytes)")

            openTab(WorkTab.Translation)
            waitForText("[de] Sample text from scan.png.", substring = true)
            openTab(WorkTab.Text)
            waitForText("Sample text from scan.png.", substring = true)
            onNodeWithText(english(Res.string.text_of_other_file, "scan.png", "other.png")).assertExists()
            openTab(WorkTab.Source)
            waitForText("other.png (2 bytes)")
        }

    @Test
    fun autoDetectShowsDetectedLanguage() =
        runComposeUiTest {
            showApp()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)

            waitForText("English, detected")
        }

    @Test
    fun firstUseOffersTheDownloadThenReadsAndSettingsListsThePacks() =
        runComposeUiTest {
            val empty = StubModelCatalog(installed = emptySet())
            val firstUse =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, empty, StubModelInstaller(empty, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(firstUse)

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            openOption(AUTO_DETECT_LABEL)
            waitForText("Russian (download needed)")
            click("Russian (download needed)")
            click(RECOGNIZE_LABEL)
            waitForText("Download language models?")
            waitForText("Russian models", substring = true)

            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText("Download language models?")).fetchSemanticsNodes().isEmpty() }
            onNodeWithText(RECOGNIZE_LABEL).assertIsEnabled()

            click(RECOGNIZE_LABEL)
            waitForText("Download language models?")
            click("Download")
            waitForText("Russian, chosen")
            assertEquals(setOf("eslav"), firstUse.state.value.installedPackIds)

            openSettings(SettingsPage.Reading)
            waitForText("Models on this device (1 of 3 installed)")
            waitForText("Download 2.0 MB")
        }

    /** The audio path as it is clicked: choose audio, first-use download, progress with Cancel, result, copy and save. */
    @Test
    fun chooseAudioDownloadTheModelCancelOnceThenWriteItDownCopyAndSave() =
        runComposeUiTest {
            val speech =
                ModelPack(
                    "speech-base", "Speech", Language.Supported.toSet(), 78 * MB, kind = PackKind.Speech,
                    accuracy = Language.Supported.associateWith { Accuracy.Experimental },
                )
            val withSpeech = StubModelCatalog(StubModelCatalog.defaultPacks() + speech, StubModelCatalog.defaultPacks().map { it.id }.toSet())
            val recognizer = SteppingRecognizer()
            val audio = AudioInput("talk.wav", 3 * MB) { Outcome.Failure("never opened") }
            val app =
                AppController(
                    scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, withSpeech,
                    StubModelInstaller(withSpeech, steps = 2, stepMillis = 0), InMemorySettingsStore(),
                    speech = SpeechInput(FixedAudioPicker(audio), recognizer),
                )
            showApp(app)

            click(AUDIO_CHOICE)
            waitForText(NO_AUDIO_HINT)
            onNodeWithText(RECOGNIZE_LABEL).assertIsNotEnabled()
            onNodeWithText(ON_DEVICE_LABEL).assertExists()
            onNodeWithText(DETECTION_NOTE).assertDoesNotExist()
            openOptions()
            waitForText(DETECTION_NOTE)
            click(CHOOSE_AUDIO_LABEL)
            waitForText("talk.wav (3.0 MB)")

            click(RECOGNIZE_LABEL)
            waitForText("Download a speech model?")
            click("Download")
            waitForText("0:12 of 1:05", substring = true)
            onNodeWithText(DETECTION_NOTE).assertDoesNotExist()
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText("0:12 of 1:05", substring = true)).fetchSemanticsNodes().isEmpty() }

            openTab(WorkTab.Source)
            click(RECOGNIZE_LABEL)
            waitForText("0:12 of 1:05", substring = true)
            recognizer.finish()
            waitForText("English, detected")
            onNodeWithText("English speech is experimental: expect mistakes.", substring = true).assertExists()
            onNodeWithText("good morning").assertExists()

            click("Copy")
            waitForText("Copied to the clipboard.")
            assertEquals("good morning", clipboard.text())
            click(SHORT_SAVE_LABEL)
            waitForText("Saved.")
            assertEquals("talk.txt", saver.savedName)

            openSettings(SettingsPage.About)
            waitForText("Credits")
            onNodeWithText(SPEECH_CREDITS).assertExists()
            backHome()
            openTab(WorkTab.Source)
            click(IMAGE_CHOICE)
            waitForText(NO_IMAGE_HINT)
        }

    @Test
    fun settingsListsASpeechModelWithItsMemoryNeedAndDownloadsIt() =
        runComposeUiTest {
            val speech =
                ModelPack("speech-small", "Speech (more accurate)", setOf(Language.English, Language.Hebrew), 250 * MB, experimental = true, kind = PackKind.Speech, memoryBytes = 2662 * MB)
            val withSpeech = StubModelCatalog(listOf(speech), installed = emptySet())
            val app =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, withSpeech, StubModelInstaller(withSpeech, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(app)
            val memory = "Needs about 2.6 GB of memory while it works."

            openSettings(SettingsPage.Speech)
            waitForText("Speech (more accurate)")
            onNodeWithText("English, Hebrew").assertExists()
            onNodeWithText(memory).assertExists()
            onNode(hasText("Download 250.0 MB") and hasClickAction()).performScrollTo().performClick()

            waitForText("Download a speech model?")
            onNodeWithText("Recognizing speech needs the model \"Speech (more accurate)\": 250.0 MB, downloaded once.").assertExists()
            onAllNodes(hasText(memory)).assertCountEquals(2)
            onNodeWithText("This speech model is experimental: expect mistakes.").assertExists()
            onNodeWithText(AUDIO_STAYS_NOTE).assertExists()
            click("Download")

            waitForText("Installed")
            assertEquals(setOf("speech-small"), app.state.value.installedPackIds)
        }

    @Test
    fun settingsSwitchesBetweenTwoSpeechModelsAndRemovesOneAfterTheConfirmation() =
        runComposeUiTest {
            val smaller = ModelPack("speech-base", "Speech (smaller)", setOf(Language.English), 74 * MB, kind = PackKind.Speech)
            val better = ModelPack("speech-small", "Speech (more accurate)", setOf(Language.English), 238 * MB, kind = PackKind.Speech)
            val both = StubModelCatalog(listOf(smaller, better))
            val settings = InMemorySettingsStore()
            val app =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, both, StubModelInstaller(both, steps = 2, stepMillis = 0), settings)
            showApp(app)

            openSettings(SettingsPage.Speech)
            waitForText("In use")
            onNode(hasText("Use this model") and hasClickAction()).performScrollTo().performClick()
            waitUntil(timeoutMillis = WAIT_MILLIS) { app.state.value.settings.speechModel == "speech-base" }
            assertEquals(smaller, app.state.value.activeSpeechPack)

            onAllNodes(hasText("Remove") and hasClickAction())[1].performScrollTo().performClick()
            waitForText("Remove \"Speech (more accurate)\"?")
            onNodeWithText("The model is deleted from this device and 238.0 MB are freed. It can be downloaded again in Settings.").assertExists()
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { app.state.value.removePrompt == null }
            assertEquals(setOf("speech-base", "speech-small"), app.state.value.installedPackIds)

            onAllNodes(hasText("Remove") and hasClickAction())[1].performScrollTo().performClick()
            waitForText("Remove \"Speech (more accurate)\"?")
            val removeButtons = onAllNodes(hasText("Remove") and hasClickAction())
            removeButtons[removeButtons.fetchSemanticsNodes().size - 1].performClick()

            waitUntil(timeoutMillis = WAIT_MILLIS) { app.state.value.installedPackIds == setOf("speech-base") }
            waitForText("Removed Speech (more accurate).")
            onNode(hasText("Download 238.0 MB") and hasClickAction()).assertExists()
        }

    @Test
    fun afterAnUpdateAutoDetectSaysWhyItOffersTheDownloadThenReads() =
        runComposeUiTest {
            val updated = StubModelCatalog(installed = setOf("hebrew"), outdated = setOf("latin-cjk", "eslav"))
            val controller =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, updated, StubModelInstaller(updated, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(controller)

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("This version reads with new models, so a download is needed again.")
            waitForText("needs 2 model packs: 47.0 MB", substring = true)

            click("Download")
            waitForText("English, detected")
            assertEquals(setOf("hebrew", "latin-cjk", "eslav"), controller.state.value.installedPackIds)
        }

    @Test
    fun aDoubtedReadingShowsTheHintAboveTheTextAndAGoodOneDoesNot() =
        runComposeUiTest {
            val engine = FixedEngine(RecognitionResult(", . 4", Language.English, detected = true, lowQuality = true))
            val doubting = AppController(scope, engine, StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(doubting)

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("English, detected")
            onNodeWithText(LOW_QUALITY_HINT).assertExists()
            onNodeWithText(", . 4").assertExists()
            onNodeWithText("Copy").assertIsEnabled()

            openTab(WorkTab.Source)
            engine.result = RecognitionResult("Hello world", Language.English, detected = true)
            click(RECOGNIZE_LABEL)
            waitForText("Hello world")
            onNodeWithText(LOW_QUALITY_HINT).assertDoesNotExist()
        }

    @Test
    fun theHintOffersTheMissingReadingModelsAndReadsAgainWithThem() =
        runComposeUiTest {
            val partial = StubModelCatalog(installed = setOf("latin-cjk"))
            val engine = FixedEngine(RecognitionResult(", . 4", Language.English, detected = true, lowQuality = true))
            val app = AppController(scope, engine, StubTranslator(latencyMillis = 0), picker, saver, partial, StubModelInstaller(partial, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(app)

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("English, detected")
            val missing = partial.packs.filter { it.id != "latin-cjk" }
            val names = missing.joinToString { it.displayName }
            val label = english(Res.string.install_and_read_again, names, "19.0 MB")
            onNodeWithText(label).assertExists()

            engine.result = RecognitionResult("Привет", Language.Russian, detected = true)
            click(label)
            waitForText("Reading Russian, Hebrew needs 2 model packs: 19.0 MB", substring = true)
            click("Download")
            waitForText("Russian, detected")
            onNodeWithText(LOW_QUALITY_HINT).assertDoesNotExist()
        }

    @Test
    fun theHintOffersOneOnlineReadingAskingForTheKeyAndTheConsentAndLeavingTheSettingAlone() =
        runComposeUiTest {
            val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")
            val online = FixedEngine(RecognitionResult("Read by the fake.", Language.Hebrew, detected = false))
            val keys = InMemoryApiKeyStore()
            val engine = FixedEngine(RecognitionResult("junk", Language.Hebrew, detected = false, lowQuality = true))
            val app =
                AppController(scope, engine, StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore(), OnlineReading(listOf(OnlineProvider(reader) { online }), keys))
            showApp(app)

            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("Hebrew, chosen")
            onNodeWithText(english(Res.string.read_with_service_note, reader.name)).assertExists()
            val readOnline = english(Res.string.read_with_service, reader.name)

            // No key yet: the page of the API keys opens, while images are still read on the device; Back leads to the text.
            click(readOnline)
            waitForText(keyLine(KeyStatus.Missing, emptyList()))
            enterKey(reader.name)
            assertEquals(Outcome.Success("secret-key"), runBlocking { keys.load(reader.id) })

            // The key is there, the consent is not: the usual question, then the one reading.
            click("← Back")
            click(readOnline)
            waitForText(consentTitle(reader.name))
            click("Send")
            waitForText("Read by the fake.")
            onNodeWithText(LOW_QUALITY_HINT).assertDoesNotExist()
            onNodeWithText(readOnline).assertDoesNotExist()
            assertEquals(null, app.state.value.settings.onlineReader)

            onNodeWithText(ON_DEVICE_LABEL).assertExists()
        }

    @Test
    fun selectedResultTextCopiesWithCtrlCAndCtrlInsert() =
        runComposeUiTest {
            showReading("Hello world")

            for (copyKey in listOf(Key.C, Key.Insert)) {
                clipboard.entry = null
                onNodeWithText("Hello world").performTextInputSelection(TextRange(0, "Hello world".length))
                onNodeWithText("Hello world").performKeyInput {
                    keyDown(Key.CtrlLeft)
                    pressKey(copyKey)
                    keyUp(Key.CtrlLeft)
                }
                waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.entry != null }
                assertEquals("Hello world", clipboard.text(), "Ctrl+${copyKey}")
            }
        }

    /**
     * M4 hand test, finding 5: a Hebrew word selected with the mouse put other letters on the clipboard. The text is one
     * line twice, so the letters of both are drawn at the same places across. The layout places the last line rightly,
     * so that line says where to drag over the word on the first one.
     */
    @Test
    fun aHebrewWordDraggedOverIsWhatCtrlCCopies() = checkDraggedWordIsCopied("קנינו שתי חבילות גדולות", "חבילות")

    @Test
    fun anEnglishWordDraggedOverIsWhatCtrlCCopies() = checkDraggedWordIsCopied("we bought two large barrels", "large")

    /** Drags the mouse from where [word] begins to where it ends (right to left in Hebrew) and presses Ctrl+C. */
    private fun checkDraggedWordIsCopied(line: String, word: String) =
        runComposeUiTest {
            showReading("$line\n$line")

            val result = onNode(hasText(word, substring = true))
            val layout = resultTextLayout(word)
            val start = line.indexOf(word)
            val startOnLast = line.length + 1 + start
            val first = layout.getBoundingBox(startOnLast)
            val last = layout.getBoundingBox(startOnLast + word.length - 1)
            val rightToLeft = layout.getBidiRunDirection(startOnLast) == ResolvedTextDirection.Rtl
            val down = layout.getBoundingBox(start).center.y
            val from = Offset(if (rightToLeft) first.right - EDGE else first.left + EDGE, down)
            val to = Offset(if (rightToLeft) last.left + EDGE else last.right - EDGE, down)
            result.performMouseInput {
                moveTo(from)
                press()
                moveTo(to)
                release()
            }
            result.performKeyInput {
                keyDown(Key.CtrlLeft)
                pressKey(Key.C)
                keyUp(Key.CtrlLeft)
            }

            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.entry != null }
            assertEquals(word, clipboard.text())
        }

    @Test
    fun aSelectionOverSeveralLinesIsCopiedWithItsLineBreaks() =
        runComposeUiTest {
            val text = "שלום עולם.\nשלום."
            showReading(text)

            val result = onNode(hasText("עולם", substring = true))
            result.performTextInputSelection(TextRange(0, text.length))
            result.performKeyInput {
                keyDown(Key.CtrlLeft)
                pressKey(Key.C)
                keyUp(Key.CtrlLeft)
            }

            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.entry != null }
            assertEquals(text, clipboard.text())
        }

    /** Reads an image whose text is [text] and stays in the Text tab. */
    private fun ComposeUiTest.showReading(text: String) = showReading(RecognitionResult(text, Language.English, detected = true))

    private fun ComposeUiTest.showReading(result: RecognitionResult) {
        val engine = FixedEngine(result)
        showApp(AppController(scope, engine, StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore()))
        click(CHOOSE_IMAGE_LABEL)
        waitForText("scan.png (3 bytes)")
        click(RECOGNIZE_LABEL)
        waitForText("English, detected")
    }

    /** Hand test finding 9: after Cancel the progress indicator stayed, and then every button was off, until the engine left its native step. */
    @Test
    fun cancelFreesTheScreenAtOnceWhileTheEngineIsStillStopping() =
        runComposeUiTest {
            val engine = StuckEngine()
            val reading = AppController(scope, engine, StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore())
            showApp(reading)
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("Cancel")

            click("Cancel")
            try {
                waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText("Cancel")).fetchSemanticsNodes().isEmpty() }
                openTab(WorkTab.Source)
                onNodeWithText(RECOGNIZE_LABEL).assertIsEnabled()
                onNodeWithText(CHOOSE_IMAGE_LABEL).assertIsEnabled()
            } finally {
                engine.release()
            }

            onNodeWithText("never shown").assertDoesNotExist()
        }

    /** Hand test, finding 14: Hebrew was laid out left to right, so it sat at the left edge with the full stop on the right. */
    @Test
    fun hebrewResultTextIsLaidOutRightToLeftAndAlignedRight() = checkResultTextLayout("שלום עולם.\nשלום.", ResolvedTextDirection.Rtl)

    @Test
    fun englishResultTextIsLaidOutLeftToRightAndAlignedLeft() = checkResultTextLayout("Hello world.\nHello.", ResolvedTextDirection.Ltr)

    private fun checkResultTextLayout(text: String, direction: ResolvedTextDirection) =
        runComposeUiTest {
            showReading(text)

            val layout = resultTextLayout(text.substringBefore('\n'))
            for (line in 0 until layout.lineCount) {
                assertEquals(direction, layout.getParagraphDirection(layout.getLineStart(line)), "line $line of $text")
            }
            val atRightEdge = layout.getLineRight(0) >= layout.size.width - 1f
            assertEquals(direction == ResolvedTextDirection.Rtl, atRightEdge, "first line of $text at the right edge")
        }

    /** The layout of the result text, which is found by a [part] of one of its lines. */
    private fun ComposeUiTest.resultTextLayout(part: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = onNode(hasText(part, substring = true)).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.first()
    }

    @Test
    fun pickerErrorIsShownAndCanBeDismissed() =
        runComposeUiTest {
            picker.outcome = Outcome.Failure(FileProblem.Unreadable("scan.png", "access denied"))
            showApp()

            click(CHOOSE_IMAGE_LABEL)
            waitForText("Cannot read scan.png: access denied")
            onNodeWithText(RECOGNIZE_LABEL).assertIsNotEnabled()

            click("Dismiss")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText("Cannot read", substring = true)).fetchSemanticsNodes().isEmpty() }
        }

    @Test
    fun settingsChangeThemeAndDefaultLanguageThatHomeShows() =
        runComposeUiTest {
            showApp()

            openSettings(SettingsPage.General)
            click("Dark")
            click("Auto-detect")
            click("Hebrew")
            backHome()

            waitForText("Hebrew")
            assertEquals(ThemeMode.Dark, controller.state.value.settings.theme)
            assertEquals("Hebrew", controller.state.value.language?.displayName)
        }

    private fun translatingController(translatingCatalog: StubModelCatalog = translatingCatalog()) =
        AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, translatingCatalog, StubModelInstaller(translatingCatalog, steps = 2, stepMillis = 0), InMemorySettingsStore(), languageDetector = StubLanguageDetector())

    @Test
    fun theTextAndItsTranslationAreCopiedAndSavedApart() =
        runComposeUiTest {
            showApp(translatingController())
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            onNodeWithText("$AUTO_DETECT_LABEL → $NO_TRANSLATION_LABEL").assertExists()
            onNodeWithText(RECOGNIZE_AND_TRANSLATE_LABEL).assertDoesNotExist()

            chooseOption(NO_TRANSLATION_LABEL, "German")
            waitForText("$AUTO_DETECT_LABEL → German")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[de] Sample text from scan.png.", substring = true)
            onNodeWithText(EXPERIMENTAL_HINT).assertDoesNotExist()

            click(COPY_TRANSLATION_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.text()?.startsWith("[de] Sample text from scan.png.") == true }
            click(SHORT_SAVE_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { saver.savedName == "scan.de.txt" }

            openTab(WorkTab.Text)
            click(COPY_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.text()?.startsWith("Sample text") == true }
            click(SHORT_SAVE_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { saver.savedName == "scan.txt" }
        }

    @Test
    fun recognizeAloneThenEditTheTextAndTranslateItAgain() =
        runComposeUiTest {
            showApp(translatingController())
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            chooseOption(NO_TRANSLATION_LABEL, "German")
            click(RECOGNIZE_LABEL)
            waitForText("English, detected")
            onNodeWithText(UNDO_EDITS_LABEL).assertDoesNotExist()
            click(TRANSLATE_LABEL)
            waitForText("[de] Sample text from scan.png.", substring = true)
            onNodeWithContentDescription(OUTDATED_TAG).assertDoesNotExist()

            openTab(WorkTab.Text)
            onNode(hasSetTextAction()).performTextReplacement("My own words.")
            onNodeWithContentDescription(OUTDATED_TAG).assertExists()
            openTab(WorkTab.Translation)
            waitForText(OUTDATED_HINT)
            onNodeWithText("[de] Sample text from scan.png.", substring = true).assertExists()
            click(TRANSLATE_AGAIN_LABEL)
            waitForText("[de] My own words.")
            onNodeWithText(OUTDATED_HINT).assertDoesNotExist()

            openTab(WorkTab.Source)
            click(RECOGNIZE_LABEL)
            waitForText(REPLACE_EDITED_TITLE)
            click("Cancel")
            openTab(WorkTab.Text)
            waitForText("My own words.")

            click(UNDO_EDITS_LABEL)
            waitForText("Sample text from scan.png.", substring = true)
            onNodeWithText("My own words.").assertDoesNotExist()
            click("Undo")
            waitForText("My own words.")

            openTab(WorkTab.Source)
            click(RECOGNIZE_LABEL)
            waitForText(REPLACE_EDITED_TITLE)
            click("Replace")
            waitForText("Sample text from scan.png.", substring = true)
            onNodeWithText("My own words.").assertDoesNotExist()
        }

    @Test
    fun typeATextTranslateItClearItAndUndo() =
        runComposeUiTest {
            showApp(translatingController())
            openTab(WorkTab.Text)
            waitForText(EMPTY_TEXT_HINT)
            onNodeWithText(COPY_LABEL).assertIsNotEnabled()
            chooseOption(NO_TRANSLATION_LABEL, "German")
            onNodeWithText(TRANSLATE_LABEL).assertIsNotEnabled()

            for (letter in "Good day") {
                onNode(hasSetTextAction()).performTextInput(letter.toString())
            }
            waitForText("Good day")
            onNodeWithText(OWN_TEXT_LINE).assertExists()
            onNodeWithText(EMPTY_TEXT_HINT).assertDoesNotExist()
            click(TRANSLATE_LABEL)
            waitForText("[de] Good day")

            openTab(WorkTab.Text)
            click(CLEAR_LABEL)
            waitForText(EMPTY_TEXT_HINT)
            click("Undo")
            waitForText("Good day")
            openTab(WorkTab.Translation)
            waitForText("[de] Good day")
        }

    /** Ctrl+Z must not bring the words of an earlier text into a new one. */
    @Test
    fun undoInTheTextFieldDoesNotReachBackToAnEarlierText() =
        runComposeUiTest {
            showApp()
            openTab(WorkTab.Text)
            onNode(hasSetTextAction()).performTextInput("private words")
            waitForText("private words")
            openTab(WorkTab.Source)
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText(REPLACE_TYPED_TITLE)
            click("Replace")
            waitForText("English, detected")

            onNode(hasSetTextAction()).performClick()
            onNode(hasSetTextAction()).performKeyInput {
                keyDown(Key.CtrlLeft)
                pressKey(Key.Z)
                keyUp(Key.CtrlLeft)
            }

            waitForIdle()
            onNodeWithText("private words", substring = true).assertDoesNotExist()
            onNodeWithText("Sample text from scan.png.", substring = true).assertExists()
        }

    @Test
    fun theLinesOfThePageAreAReadOnlyViewNextToTheTextThatIsEdited() =
        runComposeUiTest {
            val page = RecognitionResult("one wrapped\nline", Language.English, detected = true, runningText = "one wrapped line")
            showReading(page)

            onNodeWithText("one wrapped line").assertExists()
            click(SHOW_LINES_LABEL)
            waitForText("one wrapped\nline")
            onNodeWithText(PAGE_LINES_NOTE).assertExists()
            onNode(hasSetTextAction()).assertDoesNotExist()
            click(HIDE_LINES_LABEL)
            waitForText("one wrapped line")
            onNode(hasSetTextAction()).assertExists()
        }

    /** The text is drawn with other line breaks than it holds (see [drawnLineBreaks]): the cursor must still follow Enter. */
    @Test
    fun theCursorGoesToTheNewLineAfterEnter() =
        runComposeUiTest {
            showReading("first")
            onNode(hasSetTextAction()).performTextReplacement("first\n")
            waitForIdle()

            val layouts = mutableListOf<TextLayoutResult>()
            onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.first()

            assertEquals(2, layout.lineCount)
            assertEquals(1, layout.getLineForOffset("first\n".length))
        }

    @Test
    fun theTargetPickerNamesTheRouteTheDownloadAndTheExperimentalMarkOnceTheSourceIsKnown() =
        runComposeUiTest {
            val catalog = translatingCatalog()
            showApp(translatingController(catalog))
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            chooseOption(AUTO_DETECT_LABEL, "English")
            openOption(NO_TRANSLATION_LABEL)

            waitForText("German")
            waitForText("Russian (download needed)")
            waitForText("Hebrew (via Russian, download needed, experimental)")
            click("Hebrew (via Russian, download needed, experimental)")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("Download language models?")
            waitForText("English to Russian, Russian to Hebrew", substring = true)
            waitForText("Part of this translation is experimental: the quality is lower.")

            click("Download")
            waitForText("${TRANSLATED_HERE_LINE.removeSuffix(".")}, via Russian.")
            waitForText(EXPERIMENTAL_HINT)
            onNodeWithText("[he] Sample text from scan.png.", substring = true).assertExists()
        }

    @Test
    fun anotherTargetIsTranslatedAfterTranslateAndTheOldTranslationStaysUntilThen() =
        runComposeUiTest {
            showApp(translatingController())
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText("English, detected")
            // Without a language there is nothing to translate into, so the button leads to the choice.
            click(CHOOSE_LANGUAGE_LABEL)
            chooseOption(NO_TRANSLATION_LABEL, "German")
            click(TRANSLATE_LABEL)
            waitForText("[de] Sample text from scan.png.", substring = true)

            chooseOption("German", "Russian (download needed)")
            waitForText("Russian is chosen now; this translation is in German.")
            onNodeWithText("[de] Sample text from scan.png.", substring = true).assertExists()
            click(TRANSLATE_LABEL)
            waitForText("Download language models?")
            click("Download")
            waitForText("[ru] Sample text from scan.png.", substring = true)
        }

    @Test
    fun settingsOffersTheDefaultTargetAndListsTheTranslationModelsWithTheExperimentalMark() =
        runComposeUiTest {
            val translating = translatingController()
            showApp(translating)

            openSettings(SettingsPage.General)
            waitForText(START_LANGUAGES_TITLE)
            click(NO_TRANSLATION_LABEL)
            click("Russian")
            assertEquals(Language.Russian, translating.state.value.settings.defaultTarget)
            click("← Back")
            click("Translation")
            waitForText("Russian to Hebrew")
            waitForText("Experimental")
            backHome()
            waitForText("$AUTO_DETECT_LABEL → Russian")
            assertEquals(Language.Russian, translating.state.value.target)
        }

    @Test
    fun settingsCreditsTheTranslationModelsOnlyWhenTheyCanTranslate() =
        runComposeUiTest {
            showApp(translatingController())
            openSettings(SettingsPage.About)
            waitForText("Credits")
            onNodeWithText("Helsinki-NLP", substring = true).assertExists()
            onNodeWithText("CC-BY 4.0", substring = true).assertExists()
        }

    @Test
    fun chooseTheOnlineReaderSaveAKeyAgreeOnceAndReadWithoutAnyModel() =
        runComposeUiTest {
            val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")
            val online = FixedEngine(RecognitionResult("Read by the fake.", Language.English, detected = true))
            val keys = InMemoryApiKeyStore()
            val empty = StubModelCatalog(installed = emptySet())
            val app =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, empty, StubModelInstaller(empty, steps = 2, stepMillis = 0), InMemorySettingsStore(), OnlineReading(listOf(OnlineProvider(reader) { online }), keys))
            showApp(app)

            openSettings(SettingsPage.Reading)
            onNodeWithText(HANDWRITING_NOTE).assertExists()
            onNodeWithText(ON_DEVICE_NOTE).assertExists()
            click(onlineLabel(reader.name))
            waitForText(keyUseLine(reader.name, KeyStatus.Missing))
            onNodeWithText(leavesDeviceNote(OnlineStep.Reading, reader.name)).assertExists()
            onNodeWithText(reader.dataUse).assertDoesNotExist()
            click(termsTitle(OnlineStep.Reading, reader.name))
            onNodeWithText(reader.dataUse).assertExists()
            onNodeWithText("Terms: ${reader.termsUrl}").assertExists()
            click(ENTER_KEY_LABEL)
            onNodeWithText(SAVE_KEY_LABEL).assertIsNotEnabled()
            enterKey(reader.name)
            waitForText(keyLine(KeyStatus.Stored, listOf(OnlineStep.Reading)))
            onNodeWithText(SAVE_KEY_LABEL).assertIsNotEnabled()
            assertEquals(Outcome.Success("secret-key"), runBlocking { keys.load(reader.id) })

            backHome()
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            onNodeWithText("Sends the image to ${reader.name}").assertExists()
            click(RECOGNIZE_LABEL)
            waitForText(consentTitle(reader.name))
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(consentTitle(reader.name))).fetchSemanticsNodes().isEmpty() }
            onNodeWithText("Read by the fake.").assertDoesNotExist()

            click(RECOGNIZE_LABEL)
            waitForText(consentTitle(reader.name))
            click("Send")
            waitForText("Read by the fake.")

            openTab(WorkTab.Source)
            click(RECOGNIZE_LABEL)
            waitForText("Read by the fake.")
            onNodeWithText(consentTitle(reader.name)).assertDoesNotExist()
            assertEquals(emptySet(), app.state.value.installedPackIds)

            openSettings(SettingsPage.Reading)
            click(ON_DEVICE_LABEL)
            backHome()
            onNodeWithText(ON_DEVICE_LABEL).assertExists()
            openTab(WorkTab.Source)
            click(RECOGNIZE_LABEL)
            waitForText("Download language models?")
            onNodeWithText(IMAGES_STAY_NOTE).assertExists()
        }

    /** M4 hand test, finding 6: "Remove key" removed the key at once, so a misclick lost it. */
    @Test
    fun removeKeyAsksFirstAndCancelKeepsTheKey() =
        runComposeUiTest {
            val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")
            val keys = InMemoryApiKeyStore()
            runBlocking { keys.save(reader.id, "secret-key") }
            val online = OnlineReading(listOf(OnlineProvider(reader) { FixedEngine(RecognitionResult("never read", Language.English, detected = true)) }), keys)
            val app =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore(), online)
            showApp(app)
            openSettings(SettingsPage.ApiKeys)
            waitForText(keyLine(KeyStatus.Stored, emptyList()))

            onNodeWithText(REMOVE_KEY_LABEL).performScrollTo().performClick()
            waitForText(removeKeyQuestion(reader.name))
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(REMOVE_KEY_TITLE)).fetchSemanticsNodes().isEmpty() }
            onNodeWithText(keyLine(KeyStatus.Stored, emptyList())).assertExists()
            assertEquals(Outcome.Success("secret-key"), runBlocking { keys.load(reader.id) })

            onNodeWithText(REMOVE_KEY_LABEL).performScrollTo().performClick()
            waitForText(removeKeyQuestion(reader.name))
            click(CONFIRM_REMOVE_LABEL)
            waitForText(keyLine(KeyStatus.Missing, emptyList()))
            onNodeWithText(REMOVE_KEY_TITLE).assertDoesNotExist()
            assertEquals(Outcome.Success(null), runBlocking { keys.load(reader.id) })
        }

    @Test
    fun switchCorrectionOnThenChooseBetweenTheTextAsWrittenAndTheCorrectedOne() =
        runComposeUiTest {
            val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")
            val online = CorrectingEngine(Outcome.Success(PageText("I have a dog.", "I have a dog.")))
            val catalog = translatingCatalog()
            val app =
                AppController(scope, StubOcrEngine(latencyMillis = 0), StubTranslator(latencyMillis = 0), picker, saver, catalog, StubModelInstaller(catalog, steps = 2, stepMillis = 0), InMemorySettingsStore(), OnlineReading(listOf(OnlineProvider(reader) { online }), InMemoryApiKeyStore()))
            showApp(app)

            openSettings(SettingsPage.Reading)
            onNodeWithText(CORRECTION_LABEL).assertDoesNotExist()
            click(onlineLabel(reader.name))
            waitForText(CORRECTION_SETTING_NOTE)
            onNodeWithText(CORRECTION_LABEL).assertIsOff().performScrollTo().performClick()
            onNodeWithText(CORRECTION_LABEL).assertIsOn()
            backHome()
            click(CHOOSE_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_LABEL)
            waitForText(consentTitle(reader.name))
            click("Send")

            waitForText("I have a dog.")
            onNodeWithText(CORRECTION_RESULT_NOTE).assertExists()
            onNodeWithText("I has a dog.").assertDoesNotExist()
            chooseOption(NO_TRANSLATION_LABEL, "German")
            click(TRANSLATE_LABEL)
            waitForText("[de] I have a dog.")

            openTab(WorkTab.Text)
            click(AS_WRITTEN_LABEL)
            waitForText("I has a dog.")
            click(COPY_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.text() == "I has a dog." }
            openTab(WorkTab.Translation)
            waitForText(OUTDATED_HINT)
            onNodeWithText("[de] I have a dog.").assertExists()
            click(TRANSLATE_AGAIN_LABEL)
            waitForText("[de] I has a dog.")

            openTab(WorkTab.Text)
            click(CORRECTED_LABEL)
            waitForText("I have a dog.")
            click(SHORT_SAVE_LABEL)
            waitUntil(timeoutMillis = WAIT_MILLIS) { saver.savedText == "I have a dog." }

            online.corrected = Outcome.Failure("No corrected text came.")
            openTab(WorkTab.Source)
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[de] I has a dog.")
            openTab(WorkTab.Text)
            waitForText("No corrected text came.")
            onNodeWithText(AS_WRITTEN_LABEL).assertDoesNotExist()
            onNodeWithText(CORRECTED_LABEL).assertDoesNotExist()
        }

    @Test
    fun settingsWithoutTranslationModelsHasNoCreditsForThem() =
        runComposeUiTest {
            showApp()
            openSettings(SettingsPage.About)
            waitForText(READING_CREDITS)
            onNodeWithText(TRANSLATION_CREDITS).assertDoesNotExist()
        }
}
