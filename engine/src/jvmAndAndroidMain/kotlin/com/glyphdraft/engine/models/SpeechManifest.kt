package com.glyphdraft.engine.models

import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName

/**
 * The files of one Whisper model: the int8 ONNX graphs ([encoder], and the [decoder] with its key/value cache), the
 * [vocabulary] and [addedTokens] of its byte-level tokens and the [generationConfig] (special token ids, the tokens to
 * suppress, the token of each language).
 */
data class SpeechModelFiles(
    val encoder: ModelFile,
    val decoder: ModelFile,
    val vocabulary: ModelFile,
    val addedTokens: ModelFile,
    val generationConfig: ModelFile,
) {
    val all: List<ModelFile> get() = listOf(encoder, decoder, vocabulary, addedTokens, generationConfig)
}

/**
 * The speech models the app can download (decisions 0032 and 0033): Whisper base, the smaller one, and Whisper small,
 * the more accurate one, both for all languages. Which of them is offered first is the app's choice (decision 0041):
 * small on a computer, base on Android. The `Xenova` conversions, pinned like the models of [ModelManifest] (URL at a
 * fixed commit, SHA-256, size); the hub marks them Apache 2.0. To change a model, change revision, hashes and sizes
 * together.
 *
 * On disk: `<models>/speech/<base or small>/<file name>`.
 */
object SpeechManifest {
    /** Pack ids are folder-safe and stable. */
    const val BASE = "speech-base"
    const val SMALL = "speech-small"

    /** Not one of the [packs]: it writes nothing down. */
    const val VOICE_DETECTOR = "voice-detector"

    private const val MB = 1024L * 1024L

    /** Peak memory while a model works, as the spike measured it (docs/spikes/m5-speech.md): 1.2 and 2.6 GB. */
    private const val BASE_MEMORY_BYTES = 1229L * MB
    private const val SMALL_MEMORY_BYTES = 2662L * MB

    private const val ENCODER = "encoder_model_quantized.onnx"
    private const val DECODER = "decoder_model_merged_quantized.onnx"

    private val vocabulary = Digest("50d6a919f0a0601d56a04eb583c780d18553aa388254ba3158eb6a00f13e2c1a", 1_036_584)
    private val addedTokens = Digest("ce949fe720c14311cb6c446e69cfe340dc669d7b006077a6feed6ae571dd7e88", 2_082)

    private val baseFiles =
        whisper(
            "base", "64da57285918e20ea79ea5c88eed7197933abaa8",
            encoder = Digest("3e345e977b55620a37c0c2b2af0644e019afdfad562dcf71eb929bb7274285f9", 23_200_850),
            decoder = Digest("a6beb6baabb66f00b6a686d828c95ffca6146d51900cbad0266cad38f64cf861", 53_707_539),
            generationConfig = Digest("3bba359e33fdd6dc1c10f71846a477d339b0242f462f70ea1dd73274caa38d05", 3_776),
        )

    private val smallFiles =
        whisper(
            "small", "2d67713f236afa48a18992566e7647f6ca848e13",
            encoder = Digest("969f5ac12974340386bf7a02ea6626003e5e2dee396ffc6ab0eec282bf55ba06", 92_324_809),
            decoder = Digest("fcfc6100dc7339e7507e10f8b274350be7c4f8d8b575f0293f94cc0e156d6d24", 156_780_950),
            generationConfig = Digest("0b7407a4e53a677f826e03c75d409e6f830663932bf43dda3b08c5efa2223279", 3_837),
        )

    private val models: Map<String, SpeechModelFiles> = mapOf(BASE to baseFiles, SMALL to smallFiles)

    /** The quality marks of decision 0032: what the plan's bar gives for each model and language. */
    private val baseAccuracy: Map<Language, Accuracy> =
        Language.Supported.associateWith { if (it == Language.Hebrew) Accuracy.Poor else Accuracy.Experimental }

    private val smallAccuracy: Map<Language, Accuracy> =
        baseAccuracy + mapOf(Language.English to Accuracy.Good, Language.Russian to Accuracy.Good)

    /**
     * In the order the UI shows them, the less accurate first (the recognizer takes the last installed one). Base is
     * experimental in every language it is not poor in (decision 0032). No pack is marked as the one to offer.
     */
    val packs: List<PackManifest> =
        listOf(
            packOf(BASE, PackName.SmallerSpeech, BASE_MEMORY_BYTES, experimental = true, baseAccuracy),
            packOf(SMALL, PackName.MoreAccurateSpeech, SMALL_MEMORY_BYTES, experimental = false, smallAccuracy),
        )

    /**
     * Silero VAD (MIT), which live text needs beside a speech model (decisions 0076 and 0079). A pack of its own, so that
     * the speech models that are installed already stay complete without it.
     */
    val voiceDetectorFile =
        pinnedFile(
            "speech/voice-detector/silero_vad.onnx",
            "https://raw.githubusercontent.com/snakers4/silero-vad/446da2ad95fc90d67a3b12e12ea3f5410b9b3ec4/src/silero_vad/data/silero_vad.onnx",
            Digest("f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31", 2_204_103),
        )

    val voiceDetector =
        PackManifest(
            ModelPack(
                id = VOICE_DETECTOR,
                name = PackName.VoiceDetector,
                languages = emptySet(),
                sizeBytes = voiceDetectorFile.sizeBytes,
                kind = PackKind.VoiceDetection,
            ),
            listOf(voiceDetectorFile),
        )

    /** [packs], with [preferredId] marked as the one to offer when no speech model is installed. */
    fun packsPreferring(preferredId: String): List<PackManifest> =
        packs.map { it.copy(pack = it.pack.copy(preferred = it.pack.id == preferredId)) }

    /** The files of the speech pack [packId]; null when it is not one. */
    fun filesOf(packId: String): SpeechModelFiles? = models[packId]

    private fun packOf(
        id: String,
        name: PackName,
        memoryBytes: Long,
        experimental: Boolean,
        accuracy: Map<Language, Accuracy>,
    ): PackManifest {
        val files = models.getValue(id).all
        val pack =
            ModelPack(
                id = id,
                name = name,
                languages = Language.Supported.toSet(),
                sizeBytes = files.sumOf { it.sizeBytes },
                experimental = experimental,
                kind = PackKind.Speech,
                memoryBytes = memoryBytes,
                accuracy = accuracy,
            )
        return PackManifest(pack, files)
    }

    private fun whisper(
        size: String,
        revision: String,
        encoder: Digest,
        decoder: Digest,
        generationConfig: Digest,
    ): SpeechModelFiles {
        fun file(name: String, digest: Digest) =
            pinnedFile("speech/$size/$name", xenovaUrl("whisper-$size", revision, name), digest)

        return SpeechModelFiles(
            encoder = file(ENCODER, encoder),
            decoder = file(DECODER, decoder),
            vocabulary = file("vocab.json", vocabulary),
            addedTokens = file("added_tokens.json", addedTokens),
            generationConfig = file("generation_config.json", generationConfig),
        )
    }
}
