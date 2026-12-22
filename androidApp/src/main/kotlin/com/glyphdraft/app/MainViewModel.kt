package com.glyphdraft.app

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.core.LoggingOcrEngine
import com.glyphdraft.core.LoggingSpeechRecognizer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.ResultBridge
import com.glyphdraft.core.knownLanguages
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.OnnxSelfTest
import com.glyphdraft.engine.TesseractSelfTest
import com.glyphdraft.engine.keys.KeystoreKeyProtection
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.AndroidImageDecoder
import com.glyphdraft.engine.online.AndroidJpegEncoder
import com.glyphdraft.engine.onlineReading
import com.glyphdraft.engine.onlineRecognition
import com.glyphdraft.engine.onlineTranslation
import com.glyphdraft.engine.playback.AndroidAudioPlayer
import com.glyphdraft.engine.settings.FileSettingsStore
import com.glyphdraft.engine.speech.AndroidAudioDecoder
import com.glyphdraft.ui.CameraHost
import com.glyphdraft.ui.PreviewDecoder
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.state.workToKeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Composition root on Android. It outlives the activity, so the screen state survives rotation; the activity
 * only attaches its picker launchers to the two bridges. When the system closes the app in the background, the text and the
 * translation come back through [savedState] (decision 0061).
 *
 * The data folder is the app-private `filesDir`: models in `models/`, the log file in `logs/`. Messages go to logcat
 * (the smoke test reads it) and to the log file.
 */
class MainViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    /** The picker of images and of audio; the input is the MIME type to offer. */
    val openBridge = ResultBridge<String, Uri>()
    val saveBridge = ResultBridge<String, Uri>()

    private val dataDirectory = application.filesDir.toPath()
    private val fileLog = FileLog(dataDirectory.resolve("logs").resolve("glyphdraft.log"))

    private val decoder = AndroidImageDecoder()

    val previews: PreviewDecoder = AndroidPreviewDecoder(decoder)

    /** It outlives the activity too, so a turn of the phone does not stop the sound. */
    val player: AudioPlayer = AndroidAudioPlayer(application, ::logRecognition)

    /** What the camera screen draws. */
    val camera: CameraHost = AndroidCameraHost(previews)

    private val audioDecoder = AndroidAudioDecoder()

    // The models are opened on first use, so building the engine costs nothing at start.
    // The smaller speech model is offered: the other needs memory a phone may not have (decision 0041).
    private val engine = OnDeviceEngine(dataDirectory.resolve("models"), decoder, audioDecoder, SpeechManifest.BASE)

    // Sends nothing by itself: an image goes online only when the user chose a reader and agreed to it.
    private val online =
        onlineReading(dataDirectory, decoder, AndroidJpegEncoder(), KeystoreKeyProtection(), fileLog) { reader, model, reading ->
            LoggingOcrEngine(reading, "${reader.id}, model ${model.id}", ::logRecognition)
        }

    // The same holds for audio and the speech services.
    private val onlineSpeech =
        onlineRecognition(online, audioDecoder) { recognizer, hearing ->
            LoggingSpeechRecognizer(hearing, recognizer.id, ::logRecognition)
        }

    private val workKeeper = WorkKeeper(savedState, ::logRecognition)

    val controller =
        AppController(
            scope = viewModelScope,
            onDevice = LoggingOcrEngine(engine.engine, log = ::logRecognition),
            translator = engine.translator,
            picker = AndroidImagePicker(application.contentResolver, openBridge),
            saver = AndroidTextSaver(application.contentResolver, saveBridge),
            catalog = engine.catalog,
            installer = engine.installer,
            settingsStore =
                FileSettingsStore(
                    dataDirectory.resolve("settings.properties"),
                    engine.catalog.knownLanguages().toList(),
                    fileLog,
                ),
            online = online,
            onlineTranslation = onlineTranslation(online),
            languageDetector = engine.languageDetector,
            layout = AppLayout.Phone,
            offersCamera = application.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY),
            speech =
                SpeechInput(
                    AndroidAudioPicker(application.contentResolver, openBridge),
                    LoggingSpeechRecognizer(engine.speech, log = ::logRecognition),
                    onlineSpeech,
                ),
            keptWork = workKeeper.kept(),
        )

    init {
        workKeeper.keep { controller.state.value.workToKeep() }

        // Frees the space of models that an earlier version downloaded and this one replaced.
        viewModelScope.launch {
            when (val outcome = engine.removeRetiredModels()) {
                is Outcome.Success -> {
                    if (outcome.value.isNotEmpty()) {
                        logInfo("removed old model files: ${outcome.value.joinToString()}")
                    }
                }
                is Outcome.Failure -> logError(outcome.message, outcome.cause)
            }
        }

        // Proves that ONNX Runtime and Tesseract load on this device; scripts/smoke-android.sh looks for the lines.
        viewModelScope.launch(Dispatchers.Default) {
            when (val outcome = OnnxSelfTest.run()) {
                is Outcome.Success -> logInfo(outcome.value)
                is Outcome.Failure -> logError("engine self-test failed: ${outcome.message}", outcome.cause)
            }

            when (val outcome = TesseractSelfTest.run()) {
                is Outcome.Success -> logInfo(outcome.value)
                is Outcome.Failure -> logError("tesseract self-test failed: ${outcome.message}", outcome.cause)
            }
        }
    }

    override fun onCleared() {
        player.close()
        engine.close()
        super.onCleared()
    }

    private fun logRecognition(message: String, cause: Throwable?) {
        if (cause == null) {
            logInfo(message)
        } else {
            logError(message, cause)
        }
    }

    private fun logInfo(message: String) {
        Log.i(TAG, message)
        fileLog.info(message)
    }

    private fun logError(message: String, cause: Throwable?) {
        Log.e(TAG, message, cause)
        if (cause == null) {
            fileLog.info(message)
        } else {
            fileLog.error(message, cause)
        }
    }

    private companion object {
        const val TAG = "GlyphDraft"
    }
}
