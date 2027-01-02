package com.glyphdraft.engine

import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.LiveSpeechRecognizer
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.Translator
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.HttpModelInstaller
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.models.RetiredModelFiles
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.TranslationManifest
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.PaddleModels
import com.glyphdraft.engine.ocr.PaddleReader
import com.glyphdraft.engine.ocr.TesseractHebrewReader
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.speech.OnDeviceSpeechRecognizer
import com.glyphdraft.engine.speech.live.OnDeviceLiveRecognizer
import com.glyphdraft.engine.translation.OnDeviceTranslator
import com.glyphdraft.engine.translation.OnnxDirectionSource
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The real engine of the apps, put together once so the two composition roots do not repeat the wiring: the model
 * catalog over `<data>/models` (reading packs, speech packs, the voice detector, one pack per translation direction), the
 * installer that downloads into it, the [OcrEngine] that reads with what is installed, the [SpeechRecognizer] (over the
 * platform's [AudioDecoder]; it loads its model for one audio at a time, so [close] has nothing of it to release) and
 * the [Translator]. The models are opened on first use, so building this is cheap.
 *
 * [preferredSpeechPack] is the speech model offered when none is installed, by its id in [SpeechManifest]: each app
 * chooses for its platform (decision 0041); the smaller one unless it asks for another.
 *
 * [close] releases the loaded models; call it when no read or translation is running. The apps keep one instance for
 * the life of the process.
 */
class OnDeviceEngine(
    private val modelsDirectory: Path,
    decoder: ImageDecoder,
    audioDecoder: AudioDecoder,
    preferredSpeechPack: String = SpeechManifest.BASE,
) : AutoCloseable {
    private val fileCatalog =
        FileModelCatalog(
            ModelManifest.packs + SpeechManifest.packsPreferring(preferredSpeechPack) + SpeechManifest.voiceDetector + TranslationManifest.packs,
            modelsDirectory,
        )

    /** Tells the language of a text that the user typed; the reader uses the same one. */
    val languageDetector: LanguageDetector = TextLanguageDetector()
    private val ocrEngine =
        OnDeviceOcrEngine(
            decoder = decoder,
            catalog = fileCatalog,
            paddle = PaddleReader(PaddleModels(fileCatalog)),
            languageDetector = languageDetector,
            hebrew = TesseractHebrewReader(fileCatalog),
        )

    private val onDeviceTranslator = OnDeviceTranslator(fileCatalog, OnnxDirectionSource(fileCatalog))

    val catalog: ModelCatalog = fileCatalog
    val installer: ModelInstaller = HttpModelInstaller(fileCatalog)
    val engine: OcrEngine = ocrEngine
    val speech: SpeechRecognizer = OnDeviceSpeechRecognizer(fileCatalog, audioDecoder)
    val translator: Translator = onDeviceTranslator

    /** Writes speech down while it is recorded. What it starts holds its models until it is stopped; [close] does not. */
    fun liveSpeech(log: (String, Throwable?) -> Unit): LiveSpeechRecognizer = OnDeviceLiveRecognizer(fileCatalog, log)

    /**
     * Deletes the models that earlier versions downloaded and this one replaced; the apps call it at start. A file that
     * still tells that a replacement has to be offered stays until that is installed ([FileModelCatalog.removable]).
     */
    suspend fun removeRetiredModels(): Outcome<List<String>> =
        withContext(Dispatchers.IO) {
            RetiredModelFiles(modelsDirectory, fileCatalog.removable(ModelManifest.retiredPaths)).remove()
        }

    override fun close() {
        ocrEngine.close()
        onDeviceTranslator.close()
    }
}
