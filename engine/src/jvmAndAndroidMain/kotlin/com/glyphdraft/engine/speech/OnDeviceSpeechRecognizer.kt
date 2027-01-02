package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.engine.models.FileModelCatalog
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
    catalog: FileModelCatalog,
    private val audioDecoder: AudioDecoder,
) : SpeechRecognizer {
    private val models = SpeechModels(catalog)

    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            val pack = models.active(chosen = model)
            if (pack == null) {
                Outcome.Failure(ModelProblem.SpeechNotInstalled)
            } else {
                // The file first: one that cannot be read is told at once, before the model is loaded.
                when (val opened = audioDecoder.open(audio)) {
                    is Outcome.Failure -> opened
                    is Outcome.Success -> opened.value.use { transcribe(pack.id, it, languageHint, onProgress) }
                }
            }
        }

    private suspend fun transcribe(
        packId: String,
        samples: AudioSamples,
        languageHint: Language?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        when (val whisper = models.open(packId)) {
            is Outcome.Failure -> whisper
            is Outcome.Success ->
                whisper.value.network.use {
                    WhisperTranscriber(whisper.value.reader).transcribe(samples, languageHint, onProgress)
                }
        }
}
