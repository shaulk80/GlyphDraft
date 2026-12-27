package com.glyphdraft.desktop

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.Translation
import com.glyphdraft.core.Translator
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.ui.App
import com.glyphdraft.ui.batch.BatchHost
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.SpeechInput
import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

/**
 * What a call of an engine took, and the memory of the process after it. The [kind] is that of the report, the [name]
 * that of the file or of the languages.
 */
internal data class EngineCall(val kind: String, val name: String, val took: Duration, val memoryAfter: Long)

private val system = ManagementFactory.getOperatingSystemMXBean() as? OperatingSystemMXBean

/** What the process has taken, in MB; on Linux that is the address space, which says little. */
internal fun processMemory(): Long = (system?.committedVirtualMemorySize ?: 0) / (1024 * 1024)

/** Notes what each call of the engines takes. */
internal class TimedEngines(private val engine: OnDeviceEngine) {
    val calls = CopyOnWriteArrayList<EngineCall>()

    val reader =
        object : OcrEngine {
            override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
                timed("read", image.name) { engine.engine.recognize(image, languageHint, correct) }
        }

    val speech =
        object : SpeechRecognizer {
            override suspend fun recognize(
                audio: AudioInput,
                languageHint: Language?,
                model: String?,
                onProgress: (SpeechProgress) -> Unit,
            ): Outcome<RecognitionResult> =
                timed("written down", audio.name) { engine.speech.recognize(audio, languageHint, model, onProgress) }
        }

    val translator =
        object : Translator {
            override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> =
                timed("translated", "${from.code}-${to.code}") { engine.translator.translate(text, from, to) }
        }

    private inline fun <T> timed(kind: String, name: String, call: () -> T): T {
        val (value, took) = measureTimedValue(call)
        calls += EngineCall(kind, name, took, processMemory())
        return value
    }
}

/**
 * The batch of the app as `main` puts it together, with the real models in [models]: the screen, the queue, the engines
 * on the device, and files and results on the disk. Only the dialogs of the system are left out: they answer [files] and
 * [results].
 */
@OptIn(ExperimentalTestApi::class)
internal class RealBatchApp(models: Path, work: Path, private val files: List<Path>, private val results: Path) : AutoCloseable {
    private val log = FileLog(work.resolve("logs").resolve("glyphdraft.log"))
    private val engine = OnDeviceEngine(models, AwtImageDecoder(), JvmAudioDecoder())
    private val chooser = FakeChooser()
    private val images = DesktopImagePicker(chooser, log)
    private val audio = DesktopAudioPicker(chooser, log)
    private val batchFiles = DesktopBatchFiles(chooser, DesktopSources(images, audio), log)
    private val timed = TimedEngines(engine)
    private var controller: AppController? = null

    val calls: List<EngineCall> get() = timed.calls

    fun show(test: ComposeUiTest) =
        test.setContent {
            val scope = rememberCoroutineScope()
            val shown =
                remember {
                    AppController(
                        scope,
                        timed.reader,
                        timed.translator,
                        images,
                        DesktopTextSaver(chooser, log),
                        engine.catalog,
                        engine.installer,
                        InMemorySettingsStore(),
                        speech = SpeechInput(audio, timed.speech),
                        languageDetector = engine.languageDetector,
                        layout = AppLayout.Pc,
                        batchHost = BatchHost(batchFiles, DesktopBatchResults(log)),
                    ).also { controller = it }
                }
            App(shown, "test")
        }

    /** Opens the batch, adds the files, and chooses the folder and the language [target], by its name on the screen. */
    fun prepare(test: ComposeUiTest, target: String) {
        chooser.several = files
        chooser.folder = results
        test.click("Batch processing: many files at once")
        test.click("Add files…")
        test.click("Don't translate")
        test.click(target)
        test.click("Choose…")
        test.waitForText(results.toString(), ANSWER_TIME)
    }

    /** Ends the work in the way of the app when its window is closed; [close] comes after it. */
    suspend fun stopWork() {
        controller?.stopWork()
    }

    override fun close() = engine.close()
}

private val ANSWER_TIME = 10.seconds
internal val RUN_TIME = 5.minutes

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitForText(text: String, atMost: Duration) {
    waitUntil("\"$text\" on the screen", atMost.inWholeMilliseconds) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }
}

/** Clicks what is called [text] as soon as it is there. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.click(text: String) {
    val button = hasText(text) and hasClickAction()
    waitUntil("the button \"$text\"", ANSWER_TIME.inWholeMilliseconds) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
    onNode(button).performClick()
    waitForIdle()
}
