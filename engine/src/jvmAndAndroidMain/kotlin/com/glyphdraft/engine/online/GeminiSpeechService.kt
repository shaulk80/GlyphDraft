package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.speech.AudioDecoder
import java.net.HttpURLConnection
import kotlin.time.Duration.Companion.seconds

/**
 * The online [SpeechRecognizer] of [OnlineRecognizerList.Gemini]: `gemini-transcribe-1` with the user's own key
 * (decision 0050). What is given to it leaves the device, so the caller asks for consent first.
 */
fun geminiSpeechRecognizer(
    keys: ApiKeyStore,
    audioDecoder: AudioDecoder,
    baseUrl: String = GeminiSpeechService.BASE_URL,
    languages: LanguageDetector = TextLanguageDetector(),
): SpeechRecognizer = OnlineSpeechRecognizer(audioDecoder, languages, GeminiSpeechService(keys, baseUrl))

/**
 * `generateContent` of the Gemini API, asked with plain HTTP (decision 0024): one request for each piece of audio, with
 * the sound inside it, so Google stores no file.
 */
internal class GeminiSpeechService(
    private val keys: ApiKeyStore,
    private val baseUrl: String = BASE_URL,
    private val poster: HttpPoster = HttpPoster(subject = "online speech service", retries = RETRIES),
) : SpeechService {
    override suspend fun connect(): Outcome<PieceWriter> =
        keys.usableKey(OnlineRecognizerList.Gemini.id, KEY_NAME, MISSING_KEY)
            .flatMap { key -> Outcome.Success(PieceWriter { wav, hint -> write(key, wav, hint) }) }

    private suspend fun write(key: String, wav: ByteArray, languageHint: Language?): Outcome<HeardPiece> {
        val headers =
            mapOf(
                "content-type" to "application/json",
                "x-goog-api-key" to key,
                "user-agent" to "GlyphDraft",
            )
        val body = GeminiMessages.request(wav, languageHint).toByteArray(Charsets.UTF_8)

        return poster
            .answerBody("$baseUrl/v1beta/models/$MODEL:generateContent", headers, body, key, ::problemOf)
            .flatMap(GeminiMessages::pieceOf)
    }

    private fun problemOf(answer: HttpAnswer): String {
        if (GeminiMessages.isKeyRefused(answer.body) || answer.status == HttpURLConnection.HTTP_FORBIDDEN) {
            return "$VENDOR did not accept the API key. Check the key."
        }
        if (answer.status != TOO_MANY_REQUESTS) {
            return statusMessage(VENDOR, answer)
        }
        if (GeminiMessages.isDailyLimit(answer.body)) {
            return "$VENDOR reports that your key has reached its limit for the day. Try again tomorrow, or use a paid key."
        }

        // What Google says here is several lines about quotas and links.
        return "$VENDOR is limiting the requests of your account. Try again later."
    }

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com"
        const val MODEL = "gemini-transcribe-1"
        const val MISSING_KEY = "Enter your Gemini API key to write down speech online."

        private const val VENDOR = "Google"
        private const val KEY_NAME = "Gemini"

        /**
         * The model is often busy for a moment (12 % of the calls of the spike), and a free key has a limit per minute
         * that a long recording reaches, so this service is asked more often and waited for longer than others.
         */
        private val RETRIES =
            RetryRules(
                attempts = 5,
                longestPause = 60.seconds,
                askedPause = { GeminiMessages.retryDelayOf(it.body) ?: it.retryAfterSeconds?.seconds },
            )
    }
}
