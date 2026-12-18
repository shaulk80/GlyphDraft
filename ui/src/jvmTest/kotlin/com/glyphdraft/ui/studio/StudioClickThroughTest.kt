package com.glyphdraft.ui.studio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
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
import com.glyphdraft.ui.APP_LICENSE
import com.glyphdraft.ui.AUDIO_CHOICE
import com.glyphdraft.ui.App
import com.glyphdraft.ui.AUTO_DETECT_LABEL
import com.glyphdraft.ui.EMPTY_TEXT_HINT
import com.glyphdraft.ui.HIDE_LINES_LABEL
import com.glyphdraft.ui.LOW_QUALITY_HINT
import com.glyphdraft.ui.NOT_TRANSLATED_HINT
import com.glyphdraft.ui.NO_TRANSLATION_LABEL
import com.glyphdraft.ui.ON_DEVICE_LABEL
import com.glyphdraft.ui.OUTDATED_HINT
import com.glyphdraft.ui.OWN_TEXT_LINE
import com.glyphdraft.ui.READ_HERE_LINE
import com.glyphdraft.ui.RECOGNIZE_AND_TRANSLATE_LABEL
import com.glyphdraft.ui.SHOW_LINES_LABEL
import com.glyphdraft.ui.START_LANGUAGES_TITLE
import com.glyphdraft.ui.TRANSLATE_AGAIN_LABEL
import com.glyphdraft.ui.TRANSLATE_LABEL
import com.glyphdraft.ui.WAIT_MILLIS
import com.glyphdraft.ui.click
import com.glyphdraft.ui.plainText
import com.glyphdraft.ui.plainTextClipEntry
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.waitForText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val STUB_TEXT = "Sample text from scan.png."

private val englishToGerman =
    ModelPack("mt-en-de", "English to German", emptySet(), 1L, TranslationDirection(Language.English, Language.German))

private val reader =
    OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("one", "One")), "https://example.test/terms", "The image goes to a fake.")

private class PicksScan : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(ImageInput("scan.png", byteArrayOf(1, 2, 3)))
}

private class PicksTalk : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> = Outcome.Success(AudioInput("talk.wav", 1024L * 1024L) { error("not opened here") })
}

private class KeepsNames : TextSaver {
    val names = mutableListOf<String>()

    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> {
        names += suggestedName
        return Outcome.Success(true)
    }
}

private class Reads(private val result: RecognitionResult) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        Outcome.Success(result)
}

/** Reports how far it is and then never ends by itself. */
private class HearsForever : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        onProgress(SpeechProgress(done = 12.seconds, total = 65.seconds))
        return CompletableDeferred<Outcome<RecognitionResult>>().await()
    }
}

/** In-memory, so that the test never touches the clipboard of the system. */
private class MemoryClipboard : Clipboard {
    private var entry: ClipEntry? = null

    val text: String? get() = (entry?.plainText() as? Outcome.Success)?.value

    @Suppress("OVERRIDE_DEPRECATION")
    override val nativeClipboard = java.awt.datatransfer.Clipboard("test")

    override suspend fun getClipEntry(): ClipEntry? = entry

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        entry = clipEntry
    }

    fun hold(text: String) {
        entry = plainTextClipEntry(text)
    }
}

/** The window of a computer, the way the owner works in it: everything is on one screen. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class StudioClickThroughTest {
    private val saver = KeepsNames()
    private val clipboard = MemoryClipboard()
    private val packs = StubModelCatalog.defaultPacks() + englishToGerman
    private val catalog = StubModelCatalog(packs, packs.map { it.id }.toSet())
    private var exits = 0

    private fun ComposeUiTest.showStudio(engine: OcrEngine = StubOcrEngine(latencyMillis = 0)) {
        val controller =
            AppController(
                CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
                engine,
                StubTranslator(latencyMillis = 0),
                PicksScan(),
                saver,
                catalog,
                StubModelInstaller(catalog, steps = 2, stepMillis = 0),
                InMemorySettingsStore(),
                OnlineReading(listOf(OnlineProvider(reader) { StubOcrEngine(latencyMillis = 0) }), InMemoryApiKeyStore()),
                SpeechInput(PicksTalk(), HearsForever()),
                languageDetector = StubLanguageDetector(),
                layout = AppLayout.Pc,
            )
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                App(controller, "1.2.3", onExit = { exits++ })
            }
        }
    }

    private fun ComposeUiTest.menu(name: String, item: String) {
        openMenu(name)
        waitForText(item)
        menuItem(item).performClick()
        waitForIdle()
    }

    /** The name in the menu bar; a page of Settings has the same one. */
    private fun ComposeUiTest.openMenu(name: String) {
        val isMenu = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        onNode(hasText(name) and isMenu).performClick()
    }

    /** An item of the open menu; the panes have buttons of the same name, which come first. */
    private fun ComposeUiTest.menuItem(item: String): SemanticsNodeInteraction {
        val nodes = onAllNodes(hasText(item) and hasClickAction())
        return nodes[nodes.fetchSemanticsNodes().lastIndex]
    }

    private fun ComposeUiTest.editor() = onNode(hasSetTextAction())

    private fun ComposeUiTest.recognizeScan() {
        click(OPEN_IMAGE_LABEL)
        waitForText("scan.png (3 bytes)")
        click(RECOGNIZE_LABEL)
        waitForText("English, detected")
    }

    private fun ComposeUiTest.chooseGerman() {
        click(NO_TRANSLATION_LABEL)
        click("German")
    }

    private fun ComposeUiTest.pressWithCtrl(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(key)
            keyUp(Key.CtrlLeft)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun recognizeEditAndTranslateAgainWithoutLeavingTheScreen() =
        runComposeUiTest {
            showStudio()
            onNodeWithText(OPEN_IMAGE_HINT).assertExists()
            onNodeWithText(EMPTY_TEXT_HINT).assertExists()
            onNodeWithText(NO_TARGET_HINT).assertExists()
            for (step in listOf(RECOGNIZE_LABEL, TRANSLATE_LABEL, RECOGNIZE_AND_TRANSLATE_LABEL)) {
                onNodeWithText(step).assertIsNotEnabled()
            }

            chooseGerman()
            onNodeWithText(awaitedTranslation("German")).assertExists()
            click(OPEN_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            click(RECOGNIZE_AND_TRANSLATE_LABEL)
            waitForText("[de] $STUB_TEXT", substring = true)
            onNodeWithText("English, detected").assertExists()
            onNodeWithText(READ_HERE_LINE).assertExists()
            onNodeWithText("scan.png (3 bytes)").assertExists()
            onNodeWithText(OUTDATED_TAG).assertDoesNotExist()

            editor().performTextReplacement("My own words.")
            waitForText(OUTDATED_HINT)
            onNodeWithText(EDITED_TAG).assertExists()
            onNodeWithText(OUTDATED_TAG).assertExists()
            click(TRANSLATE_AGAIN_LABEL)
            waitForText("[de] My own words.")
            onNodeWithText(OUTDATED_TAG).assertDoesNotExist()

            onNodeWithContentDescription(COPY_TRANSLATION_ITEM).performClick()
            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.text == "[de] My own words." }
            onNodeWithContentDescription(SAVE_TEXT_ITEM).performClick()
            onNodeWithContentDescription(SAVE_TRANSLATION_ITEM).performClick()
            assertEquals(listOf("scan.txt", "scan.de.txt"), saver.names)
        }

    @Test
    fun aTypedTextIsTranslatedAndAConfirmationGoesByItself() =
        runComposeUiTest {
            showStudio()
            chooseGerman()
            editor().performTextInput("Good day")
            waitForText(OWN_TEXT_LINE)
            click(TRANSLATE_LABEL)
            waitForText("[de] Good day")

            onNodeWithContentDescription(CLEAR_ITEM).performClick()
            waitForText("Text and translation are cleared.")
            onNodeWithText("[de] Good day").assertDoesNotExist()
            mainClock.advanceTimeBy(9_000)
            onNodeWithText("Text and translation are cleared.").assertDoesNotExist()
        }

    @Test
    fun aDoubtedReadingWarnsInBothPanes() =
        runComposeUiTest {
            showStudio(Reads(RecognitionResult("xq zzv", Language.English, detected = true, lowQuality = true)))
            chooseGerman()
            click(OPEN_IMAGE_LABEL)
            click(RECOGNIZE_AND_TRANSLATE_LABEL)

            waitForText(LOW_QUALITY_HINT)
            onNodeWithText(NOT_TRANSLATED_HINT).assertExists()
            onNodeWithText("xq zzv").assertExists()
        }

    @Test
    fun theProgressOfSpeechShowsInItsPaneAndCancelStopsIt() =
        runComposeUiTest {
            showStudio()
            click(AUDIO_CHOICE)
            onNodeWithText(OPEN_AUDIO_HINT).assertExists()
            click(OPEN_AUDIO_LABEL)
            waitForText("talk.wav (1.0 MB)")
            click(RECOGNIZE_LABEL)

            // In the action bar and in the pane of the text.
            waitForText("Writing down the speech: 0:12 of 1:05")
            onAllNodes(hasText("Writing down the speech: 0:12 of 1:05")).assertCountEquals(2)
            onNodeWithText(RECOGNIZE_LABEL).assertIsNotEnabled()
            click("Cancel")
            onNodeWithText("Writing down the speech: 0:12 of 1:05").assertDoesNotExist()
            onNodeWithText(RECOGNIZE_LABEL).assertIsEnabled()
        }

    @Test
    fun aServiceChosenHereSaysWhatLeavesTheDeviceAndIsTheOneInSettings() =
        runComposeUiTest {
            showStudio()
            onNodeWithText(STAYS_NOTE).assertExists()
            onNodeWithText(ONLINE_ONLY_NOTE).assertExists()

            click(ON_DEVICE_LABEL)
            click("Fake reader")
            waitForText("Leaves this device: the image to Fake reader.")
            onNodeWithText(ONLINE_ONLY_NOTE).assertDoesNotExist()

            click("Settings")
            waitForText(START_LANGUAGES_TITLE)
            click("Reading")
            waitForText("Leaves this device: the image is sent to Fake reader.")
            click("Back")
            waitForText("Leaves this device: the image to Fake reader.")
        }

    @Test
    fun theFileMenuOpensSavesGoesToSettingsAndExits() =
        runComposeUiTest {
            showStudio()
            click("File")
            menuItem(SAVE_TEXT_ITEM).assertIsNotEnabled()
            menuItem(OPEN_AUDIO_LABEL).performClick()
            waitForText("talk.wav (1.0 MB)")
            onNodeWithText(SAVE_TEXT_ITEM).assertDoesNotExist()

            menu("File", OPEN_IMAGE_LABEL)
            waitForText("scan.png (3 bytes)")
            menu("Action", RECOGNIZE_LABEL)
            waitForText("English, detected")
            menu("File", SAVE_TEXT_ITEM)
            assertEquals(listOf("scan.txt"), saver.names)

            menu("File", "Settings")
            waitForText(START_LANGUAGES_TITLE)
            click("Action")
            menuItem(RECOGNIZE_LABEL).assertIsNotEnabled()
            click("Action")
            menu("About", ABOUT_ITEM)
            waitForText(APP_LICENSE)

            menu("File", "Exit")
            assertEquals(1, exits)
        }

    @Test
    fun theEditMenuWorksOnTheSelectionOfTheText() =
        runComposeUiTest {
            showStudio()
            editor().performTextInput("one two")
            editor().performTextInputSelection(TextRange(0, 4))

            menu("Edit", "Cut")
            waitForText("two")
            assertEquals("one ", clipboard.text)

            editor().performTextInputSelection(TextRange(3))
            menu("Edit", "Paste")
            waitForText("twoone ")

            clipboard.hold("new")
            menu("Edit", "Select all")
            menu("Edit", "Paste")
            waitForText("new")
            onNodeWithText("twoone ").assertDoesNotExist()
        }

    @Test
    fun undoAndRedoReachAcrossAClearedTextByMenuAndByKeys() =
        runComposeUiTest {
            showStudio()
            recognizeScan()
            menu("Edit", CLEAR_ITEM)
            waitForText(EMPTY_TEXT_HINT)

            menu("Edit", "Undo")
            waitForText(STUB_TEXT, substring = true)
            onNodeWithText("English, detected").assertExists()
            menu("Edit", "Redo")
            waitForText(EMPTY_TEXT_HINT)

            editor().performClick()
            pressWithCtrl(Key.Z)
            waitForText(STUB_TEXT, substring = true)
            pressWithCtrl(Key.Y)
            waitForText(EMPTY_TEXT_HINT)
        }

    @Test
    fun theLinesOfThePageAreSwitchedInThePaneAndInTheMenu() =
        runComposeUiTest {
            showStudio(Reads(RecognitionResult("one wrapped\nline", Language.English, detected = true, runningText = "one wrapped line")))
            recognizeScan()

            click(SHOW_LINES_LABEL)
            waitForText("one wrapped\nline")
            editor().assertDoesNotExist()
            click("Edit")
            menuItem("Paste").assertIsNotEnabled()
            menuItem(SHOW_LINES_LABEL).performClick()
            waitForText("one wrapped line")
            onNodeWithText(HIDE_LINES_LABEL).assertDoesNotExist()
        }

    @Test
    fun theMenusAreReachedWithTheKeysAndOneOpensAfterTheOther() =
        runComposeUiTest {
            showStudio()
            press(Key.F10)
            waitForText("Exit")
            press(Key.DirectionRight)
            waitForText("Paste")
            onNodeWithText("Exit").assertDoesNotExist()
            press(Key.DirectionLeft)
            press(Key.DirectionLeft)
            waitForText(ABOUT_ITEM)
            press(Key.DirectionDown)
            press(Key.Enter)
            waitForText(APP_LICENSE)
            onNodeWithText(ABOUT_ITEM).assertDoesNotExist()

            press(Key.F10)
            waitForText("Exit")
            press(Key.Escape)
            onNodeWithText("Exit").assertDoesNotExist()
        }

    @Test
    fun aMenuFollowsTheMouseAndClosesWithAClickBesideIt() =
        runComposeUiTest {
            showStudio()
            onNodeWithText("File").performMouseInput { moveTo(center) }
            click("File")
            waitForText("Exit")
            onNodeWithText("Edit").performMouseInput { moveTo(center) }
            waitForText("Paste")
            onNodeWithText("Exit").assertDoesNotExist()
            click("Edit")
            onNodeWithText("Paste").assertDoesNotExist()

            click("Edit")
            waitForText("Paste")
            onNodeWithText(NO_TARGET_HINT).performMouseInput { moveTo(center) }
            waitForIdle()
            onNodeWithText(NO_TARGET_HINT).performMouseInput {
                press()
                release()
            }
            waitForIdle()
            onNodeWithText("Paste").assertDoesNotExist()
        }

    @Test
    fun aDividerFollowsTheMouseWithinItsLimits() =
        runComposeUiTest {
            showStudio()
            val divider = onNode(hasContentDescription("Source and text", substring = true))
            val start = divider.share()

            divider.performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(100f, 0f))
                release()
            }
            waitForIdle()
            val wider = divider.share()
            assertTrue(wider > start, "$wider after $start")

            divider.performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(-5_000f, 0f))
                release()
            }
            waitForIdle()
            assertEquals(0.26f, divider.share())
            onNodeWithText(AUTO_DETECT_LABEL).assertExists()
        }

    private fun SemanticsNodeInteraction.share(): Float {
        val range: ProgressBarRangeInfo? = fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
        return assertNotNull(range).current
    }
}
