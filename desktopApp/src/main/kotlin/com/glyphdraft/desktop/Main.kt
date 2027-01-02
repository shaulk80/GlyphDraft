package com.glyphdraft.desktop

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.AudioSaver
import com.glyphdraft.core.LoggingOcrEngine
import com.glyphdraft.core.LoggingSpeechRecognizer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.knownLanguages
import com.glyphdraft.engine.JavaCppNativeLibraries
import com.glyphdraft.engine.JnaNativeLibraries
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.OnnxNativeLibraries
import com.glyphdraft.engine.OnnxSelfTest
import com.glyphdraft.engine.TesseractSelfTest
import com.glyphdraft.engine.keys.desktopKeyProtection
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.online.AwtJpegEncoder
import com.glyphdraft.engine.onlineReading
import com.glyphdraft.engine.onlineRecognition
import com.glyphdraft.engine.onlineTranslation
import com.glyphdraft.engine.playback.JvmAudioPlayer
import com.glyphdraft.engine.recording.JavaSoundInput
import com.glyphdraft.engine.recording.MicrophoneRecorder
import com.glyphdraft.engine.recording.MicrophoneSettings
import com.glyphdraft.engine.recording.RecordingFolder
import com.glyphdraft.engine.settings.FileSettingsStore
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.ui.App
import com.glyphdraft.ui.batch.BatchHost
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.recording_file_name
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.RecordingHost
import com.glyphdraft.ui.state.SpeechInput
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.file.Path
import org.jetbrains.compose.resources.getString

private const val DEV_VERSION = "dev"

/** For the name of a file, which can have no colon on Windows. */
private val recordingTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm")

fun main() {
    val version = System.getProperty("jpackage.app-version") ?: DEV_VERSION
    val dataDirectory = DataDirectory.resolve()
    val log = FileLog(dataDirectory.resolve("logs").resolve("glyphdraft.log"))
    val logged = log.info("GlyphDraft $version starting")
    if (logged is Outcome.Failure) {
        System.err.println(logged.message)
    }
    prepareNativeLibraries(dataDirectory, log)
    runEngineSelfTest(log)

    // The models are opened on first use, so building the engine costs nothing at start.
    val decoder = AwtImageDecoder()
    // A computer has the memory for the more accurate speech model, so it is the one offered (decision 0041).
    val audioDecoder = JvmAudioDecoder()
    val engine = OnDeviceEngine(dataDirectory.resolve("models"), decoder, audioDecoder, SpeechManifest.SMALL)
    val onDevice = LoggingOcrEngine(engine.engine) { message, cause -> logOutcome(log, message, cause) }
    val speech = LoggingSpeechRecognizer(engine.speech) { message, cause -> logOutcome(log, message, cause) }
    // Sends nothing by itself: an image goes online only when the user chose a reader and agreed to it.
    val online =
        onlineReading(dataDirectory, decoder, AwtJpegEncoder(), desktopKeyProtection(log), log) { reader, model, reading ->
            LoggingOcrEngine(reading, "${reader.id}, model ${model.id}") { message, cause -> logOutcome(log, message, cause) }
        }
    // The same holds for audio and the speech services.
    val onlineSpeech =
        onlineRecognition(online, audioDecoder) { recognizer, hearing ->
            LoggingSpeechRecognizer(hearing, recognizer.id) { message, cause -> logOutcome(log, message, cause) }
        }
    val player = JvmAudioPlayer { message, cause -> logOutcome(log, message, cause) }
    removeRetiredModels(engine, log)
    val recordings = RecordingFolder(dataDirectory.resolve("recordings"))
    removeLeftRecordings(recordings, log)
    sealStoredKeys(online.keys)
    val icon = loadWindowIcon(log)
    val windowPlace = WindowPlaceStore(dataDirectory.resolve("window.properties"), log)
    application {
        val placed = rememberPlacedWindow(windowPlace)
        val exitScope = rememberCoroutineScope()
        val appExit = remember { AppExit(exitScope, engine, log) }
        val exit = {
            appExit.leave(
                prepare = {
                    placed.save()
                    player.close()
                },
                end = ::exitApplication,
            )
        }
        Window(
            onCloseRequest = exit,
            visible = !appExit.isLeaving,
            state = placed.state,
            title = "GlyphDraft",
            icon = icon,
        ) {
            SideEffect { window.minimumSize = leastWindowSize }
            val scope = rememberCoroutineScope()
            val chooser = remember { FileKitFileChooser(window, LastFolder(dataDirectory.resolve("last-folder.txt"), log), log) }
            val images = remember { DesktopImagePicker(chooser, log) }
            val audio = remember { DesktopAudioPicker(chooser, log) }
            val sources = remember { DesktopSources(images, audio) }
            val batchFiles = remember { DesktopBatchFiles(chooser, sources, log) }
            val controller =
                remember {
                    AppController(
                        scope,
                        onDevice,
                        engine.translator,
                        images,
                        DesktopTextSaver(chooser, log),
                        engine.catalog,
                        engine.installer,
                        FileSettingsStore(
                            dataDirectory.resolve("settings.properties"),
                            engine.catalog.knownLanguages().toList(),
                            log,
                        ),
                        online,
                        SpeechInput(audio, speech, onlineSpeech),
                        onlineTranslation = onlineTranslation(online),
                        languageDetector = engine.languageDetector,
                        layout = AppLayout.Pc,
                        batchHost = BatchHost(batchFiles, DesktopBatchResults(log)),
                        recordingHost = recordingHost(engine, recordings, DesktopAudioSaver(chooser, log), log),
                    ).also {
                        appExit.mayLeave = it::mayClose
                        appExit.stopWork = it::stopWork
                    }
                }
            App(
                controller,
                version,
                fileDrop = remember { DesktopFileDrop(sources, batchFiles, log) },
                previews = remember { DesktopPreviewDecoder(decoder, log) },
                player = player,
                onExit = exit,
            )
        }
    }
}

/** Records from the default microphone into [recordings] and writes the speech down meanwhile. Nothing is opened before. */
private fun recordingHost(engine: OnDeviceEngine, recordings: RecordingFolder, saver: AudioSaver, log: FileLog): RecordingHost {
    val logged = { message: String, cause: Throwable? -> logOutcome(log, message, cause) }
    return RecordingHost(
        MicrophoneRecorder(JavaSoundInput(MicrophoneSettings.ofThisSystem(logged)), recordings, log = logged),
        engine.liveSpeech(logged),
        saver,
        nameNow = { getString(Res.string.recording_file_name, LocalDateTime.now().format(recordingTime)) + ".wav" },
    )
}

/** [message] as a line of the log, with the exception when there is one. */
private fun logOutcome(log: FileLog, message: String, cause: Throwable?) {
    if (cause == null) {
        log.info(message)
    } else {
        log.error(message, cause)
    }
}

/** Frees the space of models that an earlier version downloaded and this one replaced. */
private fun removeRetiredModels(engine: OnDeviceEngine, log: FileLog) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        when (val outcome = engine.removeRetiredModels()) {
            is Outcome.Success -> {
                if (outcome.value.isNotEmpty()) {
                    log.info("removed old model files: ${outcome.value.joinToString()}")
                }
            }
            is Outcome.Failure -> logOutcome(log, outcome.message, outcome.cause)
        }
    }
}

/** Deletes the recordings that a crash has left behind. Another window of the app keeps its own. */
private fun removeLeftRecordings(recordings: RecordingFolder, log: FileLog) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        when (val outcome = recordings.removeLeftovers()) {
            is Outcome.Success -> {
                if (outcome.value > 0) {
                    log.info("removed recordings of an earlier run: ${outcome.value}")
                }
            }
            is Outcome.Failure -> logOutcome(log, "cannot remove old recordings: ${outcome.message}", outcome.cause)
        }
    }
}

/** Encrypts the API keys that a version up to 0.11 stored in the clear (Windows). The store logs what it did or why it failed. */
private fun sealStoredKeys(keys: ApiKeyStore) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        keys.sealStored()
    }
}

/**
 * Points ONNX Runtime, JavaCPP and JNA at the data folder. This must be done before the first use of each library,
 * which is why the engine is built after this.
 */
private fun prepareNativeLibraries(dataDirectory: Path, log: FileLog) {
    val libraries = OnnxNativeLibraries.prepare(dataDirectory.resolve("native"))
    if (libraries is Outcome.Failure) {
        log.info("ONNX Runtime stays in the temp folder: ${libraries.message}")
    }

    val cache = JavaCppNativeLibraries.prepare(dataDirectory.resolve("native").resolve("javacpp"))
    if (cache is Outcome.Failure) {
        log.info("JavaCPP stays in its default cache folder: ${cache.message}")
    }

    val jna = JnaNativeLibraries.prepare(dataDirectory.resolve("native").resolve("jna"))
    if (jna is Outcome.Failure) {
        log.info("JNA stays in the temp folder: ${jna.message}")
    }
}

/** Loads ONNX Runtime and Tesseract in the background and logs the results; the smoke test of the package looks for them. */
private fun runEngineSelfTest(log: FileLog) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        when (val outcome = OnnxSelfTest.run()) {
            is Outcome.Success -> log.info(outcome.value)
            is Outcome.Failure -> log.info("engine self-test failed: ${outcome.message}")
        }

        when (val outcome = TesseractSelfTest.run()) {
            is Outcome.Success -> log.info(outcome.value)
            is Outcome.Failure -> log.info("tesseract self-test failed: ${outcome.message}")
        }
    }
}
