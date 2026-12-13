package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.speech.AudioDecoder
import kotlin.time.Duration.Companion.seconds

/**
 * The online [SpeechRecognizer] of [OnlineRecognizerList.Gemini]: `gemini-transcribe-1` with the user's own key
 * (decision 0050). What is given to it leaves the device, so the caller asks for consent first.
 */
fun geminiSpeechRecognizer(
    keys: ApiKeyStore,
    audioDecoder: AudioDecoder,
    baseUrl: String = GeminiApi.BASE_URL,
    languages: LanguageDetector = TextLanguageDetector(),
): SpeechRecognizer = OnlineSpeechRecognizer(audioDecoder, languages, GeminiSpeechService(keys, baseUrl))

/**
 * `generateContent` of the Gemini API, asked with plain HTTP (decision 0024): one request for each piece of audio, with
 * the sound inside it, so Google stores no file.
 */
internal class GeminiSpeechService(
    private val keys: ApiKeyStore,
    private val baseUrl: String = GeminiApi.BASE_URL,
    private val poster: HttpPoster = HttpPoster(subject = "online speech service", retries = RETRIES),
) : SpeechService {
    override suspend fun connect(): Outcome<PieceWriter> =
        keys.usableKey(GeminiApi.ID, GeminiApi.KEY_NAME, MISSING_KEY)
            .flatMap { key -> Outcome.Success(PieceWriter { wav, hint -> write(key, wav, hint) }) }

    private suspend fun write(key: String, wav: ByteArray, languageHint: Language?): Outcome<HeardPiece> {
        val body = GeminiMessages.speechRequest(wav, languageHint).toByteArray(Charsets.UTF_8)

        return poster
            .answerBody(GeminiApi.urlOf(baseUrl, MODEL), GeminiApi.headers(key), body, key, GeminiApi::problemOf)
            .flatMap(GeminiMessages::pieceOf)
    }

    companion object {
        const val MODEL = "gemini-transcribe-1"
        const val MISSING_KEY = "Enter your Gemini API key to write down speech online."

        /**
         * The model is often busy for a moment (12 % of the calls of the spike), and a free key has a limit per minute
         * that a long recording reaches, so this service is asked more often and waited for longer than others.
         */
        private val RETRIES =
            RetryRules(
                attempts = 5,
                longestPause = 60.seconds,
                askedPause = GeminiApi::askedPause,
            )
    }
}
