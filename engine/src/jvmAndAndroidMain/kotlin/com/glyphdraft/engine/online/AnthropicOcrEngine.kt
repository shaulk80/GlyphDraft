package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.language.languageOf
import com.glyphdraft.engine.layout.UnplacedLayout
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.ocr.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The online [OcrEngine] of [OnlineReaderList.Anthropic]: sends the image to the Claude API with the user's own key
 * (decision 0024). One engine reads with one [model]. The image goes as pixels only, upright, at most [LONG_SIDE] pixels on the longer side and without
 * metadata. The answer is the text with its lines but without their places, so [RecognitionResult.runningText] is
 * judged from the characters ([UnplacedLayout]) and the language is told from the text.
 */
class AnthropicOcrEngine(
    private val decoder: ImageDecoder,
    private val encoder: JpegEncoder,
    private val keys: ApiKeyStore,
    private val languageDetector: LanguageDetector,
    private val baseUrl: String = ClaudeClient.BASE_URL,
    private val model: OnlineModel = OnlineReaderList.Anthropic.models.default,
) : OcrEngine {
    private val reader = OnlineReaderList.Anthropic
    private val client = ClaudeClient(keys, reader.id, baseUrl)

    /** With [correct], the one request asks for both texts (decision 0026). */
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            val answer = client.send(MISSING_KEY) { prepared(image).map { ClaudeMessages.request(model, it, correct) } }
            when (answer) {
                is Outcome.Failure -> answer
                is Outcome.Success -> read(answer.value, languageHint, correct)
            }
        }

    private fun prepared(image: ImageInput): Outcome<ByteArray> =
        decoder.decode(image.bytes).flatMap { page -> encoder.encode(ImageOps.shrink(page, LONG_SIDE)) }

    private suspend fun read(body: String, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        when (val transcript = ClaudeMessages.transcriptOf(body, correct)) {
            is Outcome.Failure -> transcript
            is Outcome.Success -> Outcome.Success(resultOf(transcript.value, languageHint))
        }

    private suspend fun resultOf(transcript: Transcript, languageHint: Language?): RecognitionResult {
        val written = transcript.written
        val language = languageHint ?: languageDetector.languageOf(written, Language.Supported, otherwise = Language.English)
        val page = UnplacedLayout.compose(written)

        return RecognitionResult(
            page.text,
            language,
            detected = languageHint == null,
            runningText = page.runningText,
            corrected = transcript.corrected?.map(UnplacedLayout::compose),
            onlineModel = ClaudeModels.nameOfAnswer(transcript.model, model),
        )
    }

    companion object {
        /** The size of the handwriting fixtures, which the accuracy figures are about. */
        const val LONG_SIDE = 2048

        private const val MISSING_KEY = "Enter your Anthropic API key to read online."
    }
}
