package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.detail
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.speechPack
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelFile
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.SpeechModelFiles
import com.glyphdraft.engine.models.fromModelFiles
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The on-device [SpeechRecognizer]: Whisper with the speech pack the user chose, else the more accurate installed one.
 * [audioDecoder] is the platform's.
 *
 * The model is loaded for one recognition and released after it: it needs 1.2 to 2.6 GB (decision 0032), which must not
 * stay taken while the text is translated.
 */
class OnDeviceSpeechRecognizer(
    private val catalog: FileModelCatalog,
    private val audioDecoder: AudioDecoder,
) : SpeechRecognizer {
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            val installed = catalog.installedPackIds.value
            val pack = catalog.packs.speechPack(installed, chosen = model)?.takeIf { it.id in installed }
            val files = pack?.let { SpeechManifest.filesOf(it.id) }
            if (files == null) {
                Outcome.Failure(ModelProblem.SpeechNotInstalled)
            } else {
                // The file first: one that cannot be read is told at once, before the model is loaded.
                when (val opened = audioDecoder.open(audio)) {
                    is Outcome.Failure -> opened
                    is Outcome.Success -> opened.value.use { transcribe(files, it, languageHint, onProgress) }
                }
            }
        }

    private suspend fun transcribe(
        files: SpeechModelFiles,
        samples: AudioSamples,
        languageHint: Language?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        when (val vocabulary = readVocabulary(files)) {
            is Outcome.Failure -> vocabulary
            is Outcome.Success ->
                when (val network = OnnxWhisperNetwork.open(catalog.pathOf(files.encoder), catalog.pathOf(files.decoder))) {
                    is Outcome.Failure -> network
                    is Outcome.Success ->
                        network.value.use {
                            WhisperTranscriber(WindowReader(it, vocabulary.value)).transcribe(samples, languageHint, onProgress)
                        }
                }
        }

    private fun readVocabulary(files: SpeechModelFiles): Outcome<WhisperVocabulary> =
        read(files.vocabulary).flatMap { vocabulary ->
            read(files.addedTokens).flatMap { added ->
                read(files.generationConfig).flatMap { config -> WhisperVocabularyReader.read(vocabulary, added, config).fromModelFiles() }
            }
        }

    private fun read(file: ModelFile): Outcome<String> =
        try {
            Outcome.Success(String(Files.readAllBytes(catalog.pathOf(file)), Charsets.UTF_8))
        } catch (e: IOException) {
            Outcome.Failure(ModelProblem.Unusable("${file.path}: ${e.detail}"), e)
        }
}
