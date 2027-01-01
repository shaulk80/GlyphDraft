package spike

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.speech.OnnxWhisperNetwork
import com.glyphdraft.engine.speech.SkippedSpeechReader
import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.WhisperTranscriber
import com.glyphdraft.engine.speech.WhisperVocabularyReader
import com.glyphdraft.engine.speech.WindowReader
import com.glyphdraft.engine.speech.fileAudioInput
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking

/** The value, or the end of the program: a spike has nobody to report to. */
fun <T> Outcome<T>.orStop(): T =
    when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> error("failed: $message")
    }

fun readAudio(file: File): FloatArray {
    val pieces = ArrayList<FloatArray>()
    JvmAudioDecoder().open(fileAudioInput(file)).orStop().use { audio ->
        while (true) {
            val piece = audio.read().orStop()
            if (piece.isEmpty()) {
                break
            }
            pieces.add(piece)
        }
    }
    val all = FloatArray(pieces.sumOf { it.size })
    var at = 0
    for (piece in pieces) {
        piece.copyInto(all, at)
        at += piece.size
    }

    return all
}

/** The product's Whisper, loaded once and kept. */
class Whisper(models: Path, pack: String) : AutoCloseable {
    private val catalog = FileModelCatalog(SpeechManifest.packs, models)
    private val files = checkNotNull(SpeechManifest.filesOf(pack)) { "unknown pack $pack" }
    private val network = OnnxWhisperNetwork.open(catalog.pathOf(files.encoder), catalog.pathOf(files.decoder)).orStop()
    private val reader =
        WindowReader(
            network,
            WhisperVocabularyReader.read(text(catalog.pathOf(files.vocabulary)), text(catalog.pathOf(files.addedTokens)), text(catalog.pathOf(files.generationConfig))).orStop(),
        )
    private val careful = SkippedSpeechReader(reader)

    /** One window as the product reads it: again when too little came. */
    fun readCarefully(samples: FloatArray, sounding: BooleanArray, language: Language?): Pair<Language?, String> =
        runBlocking {
            val read = careful.read(SpeechChunk(samples, false, samples.size.toLong(), BooleanArray(sounding.size) { !sounding[it] }), language).orStop()
            read.language to read.text
        }

    /** One window written once. */
    fun readOnce(samples: FloatArray, language: Language?): Pair<Language?, String> =
        runBlocking { reader.read(samples, language).orStop().first().let { it.language to it.text } }

    /** The whole audio as the product reads a file. */
    fun readFile(samples: FloatArray, language: Language?): String =
        runBlocking { WhisperTranscriber(reader).transcribe(Whole(samples), language) {}.orStop().text }

    override fun close() = network.close()

    private fun text(path: Path): String = String(Files.readAllBytes(path), Charsets.UTF_8)

    private class Whole(private val samples: FloatArray) : AudioSamples {
        private var at = 0
        override val duration = null

        override fun read(): Outcome<FloatArray> {
            val to = minOf(samples.size, at + AudioSamples.SAMPLE_RATE)
            val piece = samples.copyOfRange(at, to)
            at = to

            return Outcome.Success(piece)
        }

        override fun close() = Unit
    }
}
