package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.language.languageOf
import com.glyphdraft.engine.layout.UnplacedLayout
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.ocr.ImageOps
import java.net.HttpURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The online [OcrEngine] of [OnlineReaderList.Anthropic]: sends the image to the Claude API with the user's own key
 * (decision 0024). The image goes as pixels only, upright, at most [LONG_SIDE] pixels on the longer side and without
 * metadata. The answer is the text with its lines but without their places, so [RecognitionResult.runningText] is
 * judged from the characters ([UnplacedLayout]) and the language is told from the text.
 */
class AnthropicOcrEngine(
    private val decoder: ImageDecoder,
    private val encoder: JpegEncoder,
    private val keys: ApiKeyStore,
    private val languageDetector: LanguageDetector,
    private val baseUrl: String = BASE_URL,
) : OcrEngine {
    private val reader = OnlineReaderList.Anthropic
    private val poster = HttpPoster()

    /** With [correct], the one request asks for both texts (decision 0026). */
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            when (val key = usableKey()) {
                is Outcome.Failure -> key
                is Outcome.Success -> {
                    when (val jpeg = prepared(image)) {
                        is Outcome.Failure -> jpeg
                        is Outcome.Success -> read(jpeg.value, key.value, languageHint, correct)
                    }
                }
            }
        }

    private suspend fun usableKey(): Outcome<String> {
        val key =
            when (val loaded = keys.load(reader.id)) {
                is Outcome.Failure -> return loaded
                is Outcome.Success -> loaded.value ?: return Outcome.Failure("Enter your Anthropic API key to read online.")
            }

        // Checked here because the connection puts a header value that it rejects into its exception, key and all.
        if (key.any { it !in VISIBLE }) {
            return Outcome.Failure("The Anthropic API key holds characters that a key cannot have. Enter it again.")
        }

        return Outcome.Success(key)
    }

    private fun prepared(image: ImageInput): Outcome<ByteArray> =
        decoder.decode(image.bytes).flatMap { page -> encoder.encode(ImageOps.shrink(page, LONG_SIDE)) }

    private suspend fun read(jpeg: ByteArray, key: String, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val headers =
            mapOf(
                "content-type" to "application/json",
                "x-api-key" to key,
                "anthropic-version" to API_VERSION,
                "anthropic-beta" to FALLBACK_BETA,
                "user-agent" to "GlyphDraft",
            )
        val body = ClaudeMessages.request(reader.model, jpeg, correct).toByteArray(Charsets.UTF_8)
        val answer =
            when (val posted = poster.post("$baseUrl/v1/messages", headers, body)) {
                is Outcome.Failure -> return posted
                is Outcome.Success -> posted.value
            }

        if (answer.status != HttpURLConnection.HTTP_OK) {
            return Outcome.Failure(errorOf(answer).replace(key, "(key)"))
        }

        return when (val transcript = ClaudeMessages.transcriptOf(answer.body, correct)) {
            is Outcome.Failure -> transcript
            is Outcome.Success -> Outcome.Success(resultOf(transcript.value, languageHint))
        }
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
        )
    }

    private fun errorOf(answer: HttpAnswer): String {
        val said = ClaudeMessages.errorMessageOf(answer.body)?.let { ": $it" }.orEmpty()

        return when (answer.status) {
            HttpURLConnection.HTTP_UNAUTHORIZED -> "Anthropic did not accept the API key. Check the key."
            HttpURLConnection.HTTP_PAYMENT_REQUIRED -> "Anthropic reports a billing problem with your account$said"
            TOO_MANY_REQUESTS -> "Anthropic is limiting the requests of your account. Try again later$said"
            in SERVER_ERRORS -> "Anthropic is busy or has a problem (HTTP ${answer.status}). Try again later."
            else -> "Anthropic rejected the request (HTTP ${answer.status})$said"
        }
    }

    companion object {
        const val BASE_URL = "https://api.anthropic.com"

        /** The size of the handwriting fixtures, which the accuracy figures are about. */
        const val LONG_SIDE = 2048

        private const val API_VERSION = "2026-10-21"
        private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
        private const val TOO_MANY_REQUESTS = 429
        private val SERVER_ERRORS = 500..599
        private val VISIBLE = '!'..'~'
    }
}
