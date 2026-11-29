package spike

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.ocr.BoxDetector
import com.glyphdraft.engine.ocr.CharacterDictionary
import com.glyphdraft.engine.ocr.DetectionPostProcessor
import com.glyphdraft.engine.ocr.LineRecognizer
import com.glyphdraft.engine.ocr.TextRecognizer
import java.io.File
import java.io.IOException

/** The thresholds of a detector's `inference.yml`. */
data class DetectorSpec(val folder: File, val threshold: Float, val boxThreshold: Double, val unclipRatio: Double)

/**
 * A recognizer to try: the languages it is tried on, the folders with its files for a language, and how it is opened.
 * [readsLines] is true for one that wants a whole line in one crop (TrOCR).
 */
class RecognizerSpec(
    val languages: Set<Language>,
    val folder: (Language) -> File,
    val open: (File) -> Outcome<LineRecognizer>,
    val readsLines: Boolean = false,
)

/** The two model files of a TrOCR export. */
data class TrOcrFiles(val encoder: String, val decoder: String)

private val INT8_MERGED = TrOcrFiles("encoder_model_quantized.onnx", "decoder_model_merged_quantized.onnx")

/** Every model of the spike: the shipped ones from the engine's test models, the others from `data/spike-models/m4`. */
object Models {
    private val spikeFolder = File("data/spike-models/m4")
    private val shippedFolder = File("engine/build/test-models/ppocrv5")

    private val latinScript = setOf(Language.English, Language.German, Language.French, Language.Spanish)
    private val hanAndKana = setOf(Language.Chinese, Language.Japanese)

    val detectors: Map<String, DetectorSpec> =
        mapOf(
            "v5" to DetectorSpec(File(shippedFolder, "det"), 0.3f, 0.6, 1.5),
            // The shipped detector with less margin around a line.
            "v5-tight" to DetectorSpec(File(shippedFolder, "det"), 0.3f, 0.6, 1.0),
            "v6-tiny" to DetectorSpec(File(spikeFolder, "v6-det-tiny"), 0.2f, 0.4, 1.4),
            "v6-small" to DetectorSpec(File(spikeFolder, "v6-det-small"), 0.2f, 0.45, 1.4),
            "v6-medium" to DetectorSpec(File(spikeFolder, "v6-det-medium"), 0.2f, 0.45, 1.4),
        )

    val recognizers: Map<String, RecognizerSpec> =
        mapOf(
            "shipped" to paddle(latinScript + Language.Russian + hanAndKana) { File(shippedFolder, shippedPackOf(it)) },
            "latin" to paddle(latinScript) { File(shippedFolder, "latin") },
            // Auto-detect may give a Latin page to `eslav` too, so it is also tried on those languages.
            "eslav" to paddle(latinScript + Language.Russian) { File(shippedFolder, ModelManifest.ESLAV) },
            "v5-cjk" to paddle(hanAndKana + Language.English) { File(shippedFolder, "cjk") },
            "v5-en" to spikePaddle("v5-rec-en", setOf(Language.English)),
            "v5-cyrillic" to spikePaddle("v5-rec-cyrillic", setOf(Language.Russian)),
            "v5-server" to spikePaddle("v5-rec-server", hanAndKana + Language.English),
            // The tiny dictionary has no kana.
            "v6-tiny" to spikePaddle("v6-rec-tiny", latinScript + Language.Chinese),
            "v6-small" to spikePaddle("v6-rec-small", latinScript + hanAndKana),
            "v6-medium" to spikePaddle("v6-rec-medium", latinScript + hanAndKana),
            "trocr-en-small" to trOcr("trocr-en-small", Language.English, Kernel.BICUBIC, INT8_MERGED, 2),
            "trocr-en-small-fp32" to trOcr("trocr-en-small-fp32", Language.English, Kernel.BICUBIC, TrOcrFiles("encoder_model.onnx", "decoder_model_merged.onnx"), 2),
            "trocr-en-base" to trOcr("trocr-en-base", Language.English, Kernel.BILINEAR, INT8_MERGED, 2),
            "trocr-ru-kazars24" to
                trOcr("trocr-ru-kazars24", Language.Russian, Kernel.BILINEAR, TrOcrFiles("encoder_model_quantized.onnx", "decoder_model_quantized.onnx"), 0),
            // The base models again with the encoder in full precision, to see what its quantization costs.
            "trocr-en-base-fp32enc" to
                trOcr(
                    "trocr-en-base",
                    Language.English,
                    Kernel.BILINEAR,
                    TrOcrFiles("../trocr-en-base-fp32enc/encoder_model.onnx", "decoder_model_merged_quantized.onnx"),
                    2,
                ),
            "trocr-ru-kazars24-fp32enc" to
                trOcr(
                    "trocr-ru-kazars24",
                    Language.Russian,
                    Kernel.BILINEAR,
                    TrOcrFiles("../trocr-ru-kazars24-fp32enc/encoder_model.onnx", "decoder_model_quantized.onnx"),
                    0,
                ),
        )

    fun openDetector(name: String, longSide: Int): Outcome<BoxDetector> {
        val spec = detectors[name] ?: return Outcome.Failure("Unknown detector '$name'. Known: ${detectors.keys}")
        val postProcessor = DetectionPostProcessor(spec.threshold, spec.boxThreshold, spec.unclipRatio)

        return session(File(spec.folder, "inference.onnx")).flatMap { Outcome.Success(SizedDetector(it, longSide, postProcessor)) }
    }

    /** The v5 folder that served [language] when the spike ran (the app has other models since M4 task 5). */
    private fun shippedPackOf(language: Language): String =
        when (language) {
            in latinScript -> "latin"
            in hanAndKana -> "cjk"
            else -> ModelManifest.ESLAV
        }

    private fun spikePaddle(name: String, languages: Set<Language>): RecognizerSpec = paddle(languages) { File(spikeFolder, name) }

    private fun paddle(languages: Set<Language>, folder: (Language) -> File): RecognizerSpec =
        RecognizerSpec(languages, folder, { openPaddle(it) })

    private fun openPaddle(folder: File): Outcome<LineRecognizer> =
        textOf(File(folder, "inference.yml")).flatMap(CharacterDictionary::parse).flatMap { dictionary ->
            session(File(folder, "inference.onnx")).flatMap { checked(it, dictionary, folder) }
        }

    /** The product refuses a recognizer whose classes do not match its dictionary (`PaddleModels`); so does the spike. */
    private fun checked(session: OrtSession, dictionary: CharacterDictionary, folder: File): Outcome<LineRecognizer> {
        val classes = (session.outputInfo.values.first().info as? TensorInfo)?.shape?.lastOrNull() ?: -1L
        if (classes > 0 && classes != dictionary.classCount.toLong()) {
            session.close()
            return Outcome.Failure("${folder.path}: $classes classes in the model, ${dictionary.classCount} in the dictionary.")
        }

        System.err.println("${folder.name}: $classes classes in the model, ${dictionary.classCount} in the dictionary")

        return Outcome.Success(TextRecognizer(session, dictionary))
    }

    private fun trOcr(name: String, language: Language, kernel: Kernel, files: TrOcrFiles, startId: Long): RecognizerSpec =
        RecognizerSpec(
            languages = setOf(language),
            folder = { File(spikeFolder, name) },
            open = { folder ->
                textOf(File(folder, "tokenizer.json")).flatMap(TrOcrTokens::parse).flatMap { tokens ->
                    session(File(folder, files.encoder)).flatMap { encoder ->
                        session(File(folder, files.decoder)).flatMap { decoder ->
                            Outcome.Success(TrOcrRecognizer(encoder, decoder, tokens, kernel, startId))
                        }
                    }
                }
            },
            readsLines = true,
        )

    private fun textOf(file: File): Outcome<String> =
        try {
            Outcome.Success(file.readText(Charsets.UTF_8))
        } catch (e: IOException) {
            Outcome.Failure("${file.path} could not be read: ${e.message}", e)
        }

    /** As the product opens a model (`OrtSessions`): at most four threads. */
    private fun session(model: File): Outcome<OrtSession> =
        try {
            val options = OrtSession.SessionOptions()
            options.setIntraOpNumThreads(4)
            options.setSessionLogLevel(ai.onnxruntime.OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR)
            Outcome.Success(OrtEnvironment.getEnvironment().createSession(model.path, options))
        } catch (e: OrtException) {
            Outcome.Failure("${model.path} could not be loaded: ${e.message}", e)
        }
}
