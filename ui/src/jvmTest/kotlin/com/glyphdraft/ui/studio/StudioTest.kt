package com.glyphdraft.ui.studio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubLanguageDetector
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.App
import com.glyphdraft.ui.NO_TRANSLATION_LABEL
import com.glyphdraft.ui.OPEN_IMAGE_LABEL
import com.glyphdraft.ui.PreviewDecoder
import com.glyphdraft.ui.RECOGNIZE_LABEL
import com.glyphdraft.ui.batch.BatchHost
import com.glyphdraft.ui.click
import com.glyphdraft.ui.plainText
import com.glyphdraft.ui.plainTextClipEntry
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.RecordingHost
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.waitForText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.time.Duration.Companion.seconds

internal const val STUB_TEXT = "Sample text from scan.png."

private val englishToGerman =
    StubModelCatalog.translationPack(Language.English, Language.German)

private val reader =
    OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("one", "One")), "https://example.test/terms", ServiceFact.OpenAiGetsImage)

internal class PicksScan : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(ImageInput("scan.png", byteArrayOf(1, 2, 3)))
}

internal class PicksTalk : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> = Outcome.Success(AudioInput("talk.wav", 1024L * 1024L) { error("not opened here") })
}

internal class KeepsNames : TextSaver {
    val names = mutableListOf<String>()

    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> {
        names += suggestedName
        return Outcome.Success(true)
    }
}

internal class Reads(private val result: RecognitionResult) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        Outcome.Success(result)
}

/** Reports how far it is and then never ends by itself. */
internal class HearsForever : SpeechRecognizer {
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
internal class MemoryClipboard : Clipboard {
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
internal abstract class StudioTest {
    protected val saver = KeepsNames()
    protected val clipboard = MemoryClipboard()
    private val packs = StubModelCatalog.defaultPacks() + englishToGerman
    private val catalog = StubModelCatalog(packs, packs.map { it.id }.toSet())
    /** What the app is given for the batch; null for an app without one. */
    protected open val batchHost: BatchHost? = null

    /** What the app is given to record with; null for an app that does not. */
    protected open val recordingHost: RecordingHost? = null
    protected var exits = 0
        private set

    protected fun controller(engine: OcrEngine = StubOcrEngine(latencyMillis = 0)) =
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
            batchHost = batchHost,
            recordingHost = recordingHost,
        )

    protected fun ComposeUiTest.showStudio(
        engine: OcrEngine = StubOcrEngine(latencyMillis = 0),
        previews: PreviewDecoder? = null,
        player: AudioPlayer? = null,
    ): AppController {
        val controller = controller(engine)
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                App(controller, "1.2.3", previews = previews, player = player, onExit = { exits++ })
            }
        }
        return controller
    }

    protected fun ComposeUiTest.menu(name: String, item: String) {
        openMenu(name)
        waitForText(item)
        menuItem(item).performClick()
        waitForIdle()
    }

    /** The name in the menu bar; a page of Settings has the same one. */
    protected fun ComposeUiTest.openMenu(name: String) {
        val isMenu = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        onNode(hasText(name) and isMenu).performClick()
    }

    /** An item of the open menu; the panes have buttons of the same name, which come first. */
    protected fun ComposeUiTest.menuItem(item: String): SemanticsNodeInteraction {
        val nodes = onAllNodes(hasText(item) and hasClickAction())
        return nodes[nodes.fetchSemanticsNodes().lastIndex]
    }

    protected fun ComposeUiTest.editor() = onNode(hasSetTextAction())

    protected fun ComposeUiTest.recognizeScan() {
        click(OPEN_IMAGE_LABEL)
        waitForText("scan.png (3 bytes)")
        click(RECOGNIZE_LABEL)
        waitForText("English, detected")
    }

    protected fun ComposeUiTest.chooseGerman() {
        click(NO_TRANSLATION_LABEL)
        click("German")
    }

    protected fun ComposeUiTest.pressWithCtrl(key: Key, shift: Boolean = false) {
        val held = listOfNotNull(Key.CtrlLeft, Key.ShiftLeft.takeIf { shift })
        onAllNodes(isRoot()).onFirst().performKeyInput {
            held.forEach { keyDown(it) }
            pressKey(key)
            held.forEach { keyUp(it) }
        }
        waitForIdle()
    }

    protected fun ComposeUiTest.holdingCtrl(action: () -> Unit) {
        onAllNodes(isRoot()).onFirst().performKeyInput { keyDown(Key.CtrlLeft) }
        action()
        onAllNodes(isRoot()).onFirst().performKeyInput { keyUp(Key.CtrlLeft) }
        waitForIdle()
    }

    protected fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }
}
