package com.glyphdraft.desktop

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.recording.MicrophoneRecorder
import com.glyphdraft.engine.recording.OpenMicrophone
import com.glyphdraft.engine.recording.RecordingFolder
import com.glyphdraft.engine.recording.SoundInput
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.ui.App
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.RecordingHost
import com.glyphdraft.ui.state.SpeechInput
import java.nio.file.Files
import java.nio.file.Path
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val BYTES_PER_SECOND = 32_000

/** A microphone that hears the [clip] (16 kHz, mono, 16 bit) at the speed it was spoken, and then nothing. */
private class ClipMicrophone(clip: Path) : SoundInput {
    private val sound = AudioSystem.getAudioInputStream(clip.toFile()).use { it.readAllBytes() }

    override fun check(): Outcome<Unit> = Outcome.Success(Unit)

    override fun open(sampleRate: Int): Outcome<OpenMicrophone> = Outcome.Success(Opened())

    private inner class Opened : OpenMicrophone {
        override val name = "Clip"
        private val started = TimeSource.Monotonic.markNow()
        private var given = 0

        override fun read(buffer: ByteArray): Int {
            val spoken = (started.elapsedNow().toDouble(DurationUnit.SECONDS) * BYTES_PER_SECOND).toInt()
            val length = minOf(spoken - given, buffer.size).let { it - it % Short.SIZE_BYTES }
            for (index in 0 until length) {
                buffer[index] = sound.getOrElse(given + index) { 0 }
            }
            given += length
            return length
        }

        override fun close() = Unit
    }
}

/**
 * Recording as `main` puts it together, with the real models of the engine's tests, the screen, the file and the live
 * recognizer; only the microphone is a clip, and the save dialog answers at once. Without the models it does nothing.
 */
@OptIn(ExperimentalTestApi::class)
class RealRecordingTest {
    private val work = Files.createTempDirectory("glyphdraft-real-recording")
    private val recordings = work.resolve("recordings")
    private val log = FileLog(work.resolve("logs").resolve("glyphdraft.log"))
    private val logged: (String, Throwable?) -> Unit = { message, cause -> if (cause == null) log.info(message) else log.error(message, cause) }
    private val chooser = FakeChooser()
    private lateinit var controller: AppController

    private fun runRecording(test: String, block: ComposeUiTest.(OnDeviceEngine) -> Unit) {
        if (!RealModels.areThere(test, NEEDED)) {
            return
        }

        OnDeviceEngine(RealModels.folder, AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            runComposeUiTest(testTimeout = RUN_TIME) {
                setContent {
                    val scope = rememberCoroutineScope()
                    App(remember { controllerOf(scope, engine).also { controller = it } }, "test")
                }
                click("Audio")
                click("Auto-detect")
                click("English")
                click("Don't translate")
                click("German")
                click("Record")
                block(engine)
            }
        }
    }

    private fun controllerOf(scope: CoroutineScope, engine: OnDeviceEngine): AppController {
        val recorder =
            MicrophoneRecorder(ClipMicrophone(RealModels.fixtures.resolve("speech/en-s01.wav")), RecordingFolder(recordings), log = logged)
        return AppController(
            scope,
            engine.engine,
            engine.translator,
            DesktopImagePicker(chooser, log),
            DesktopTextSaver(chooser, log),
            engine.catalog,
            engine.installer,
            InMemorySettingsStore(),
            speech = SpeechInput(DesktopAudioPicker(chooser, log), engine.speech),
            layout = AppLayout.Pc,
            recordingHost = RecordingHost(recorder, engine.liveSpeech(logged), DesktopAudioSaver(chooser, log)) { "Recording.wav" },
        )
    }

    @Test
    fun whatIsSaidIsShownAndThenWrittenDownAndTranslated() =
        runRecording("whatIsSaidIsShownAndThenWrittenDownAndTranslated") {
            waitForText("brother", RUN_TIME)
            assertTrue(controller.state.value.recording != null, "the words come while the recording goes on")
            waitUntil("the end of what is said", RUN_TIME.inWholeMilliseconds) {
                controller.state.value.recording?.live?.text.orEmpty().contains("talking")
            }
            val draft = controller.state.value.recording?.live?.text.orEmpty()
            click("Stop")
            waitUntil("the translation", RUN_TIME.inWholeMilliseconds) { controller.state.value.run { session.translated != null && !busy } }
            val text = controller.state.value.session.read
            assertEquals(false, text?.isDraft)
            assertContains(text?.working.orEmpty(), "ice cream")
            println("draft: $draft\ntext: ${text?.working}\ntranslation: ${controller.state.value.session.translation?.text}")

            val target = work.resolve("kept.wav")
            chooser.toSave = target
            click("Save recording…")
            waitForText("Saved.", RUN_TIME)
            val seconds = AudioSystem.getAudioFileFormat(target.toFile()).run { frameLength / format.frameRate }
            assertTrue(seconds >= 13, "$seconds s")
            leave()
            assertTrue(Files.exists(target))
        }

    /** A model that is released while the live recognizer works with it can crash the process, and this test with it. */
    @Test
    fun theAppCanBeLeftInTheMiddleOfARecording() =
        runRecording("theAppCanBeLeftInTheMiddleOfARecording") { engine ->
            waitForText("brother", RUN_TIME)
            leave()
            engine.close()
        }

    /** As the app does after the user let the recording go: nothing of it stays. */
    private fun ComposeUiTest.leave() {
        val stopped = CoroutineScope(Dispatchers.Unconfined).launch { controller.stopWork() }
        waitUntil("the end of the work", RUN_TIME.inWholeMilliseconds) { stopped.isCompleted }
        assertEquals(emptyList(), Files.list(recordings).use { it.toList() })
    }

    private companion object {
        val NEEDED = listOf(SpeechManifest.BASE, SpeechManifest.VOICE_DETECTOR, "mt-en-de")
    }
}
