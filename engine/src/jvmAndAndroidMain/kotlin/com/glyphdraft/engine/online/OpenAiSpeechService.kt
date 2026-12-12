package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.translation.JsonReader

/**
 * The online [SpeechRecognizer] of [OnlineRecognizerList.OpenAi]: `gpt-transcribe` with the user's own key (decision
 * 0050). It costs money, and what is given to it leaves the device, so the caller asks for consent first.
 */
fun openAiSpeechRecognizer(
    keys: ApiKeyStore,
    audioDecoder: AudioDecoder,
    baseUrl: String = OpenAiSpeechService.BASE_URL,
    languages: LanguageDetector = TextLanguageDetector(),
): SpeechRecognizer = OnlineSpeechRecognizer(audioDecoder, languages, OpenAiSpeechService(keys, baseUrl))

/**
 * The transcription endpoint of OpenAI, asked with plain HTTP (decision 0024): one multipart request for each piece of
 * audio, the chosen language as a hint.
 */
internal class OpenAiSpeechService(
    private val keys: ApiKeyStore,
    private val baseUrl: String = BASE_URL,
    private val poster: HttpPoster = HttpPoster(subject = "online speech service"),
) : SpeechService {
    override suspend fun connect(): Outcome<PieceWriter> =
        keys.usableKey(OnlineRecognizerList.OpenAi.id, VENDOR, MISSING_KEY)
            .flatMap { key -> Outcome.Success(PieceWriter { wav, hint -> write(key, wav, hint) }) }

    private suspend fun write(key: String, wav: ByteArray, languageHint: Language?): Outcome<HeardPiece> {
        val body =
            MultipartBody(
                fields = fieldsFor(languageHint),
                fileField = "file",
                fileName = "audio.wav",
                fileType = "audio/wav",
                file = wav,
            )
        val headers =
            mapOf(
                "content-type" to body.contentType,
                "authorization" to "Bearer $key",
                "user-agent" to "GlyphDraft",
            )

        return poster.answerBody("$baseUrl/v1/audio/transcriptions", headers, body.bytes, key, ::problemOf).flatMap(::pieceOf)
    }

    private fun fieldsFor(languageHint: Language?): List<Pair<String, String>> {
        val model = listOf("model" to MODEL)
        if (languageHint == null) {
            return model
        }

        return model + ("languages[]" to languageHint.code)
    }

    /** An account without credit is answered like too many requests, but waiting does not help it. */
    private fun problemOf(answer: HttpAnswer): String {
        if (errorFieldOf(answer.body, "code") == NO_CREDIT) {
            return "$VENDOR reports that your account has no credit left. Check the billing of your account."
        }

        return statusMessage(VENDOR, answer)
    }

    private fun pieceOf(body: String): Outcome<HeardPiece> {
        val answer = (JsonReader.parse(body) as? Outcome.Success)?.value as? Map<*, *>
        val text = answer?.get("text") as? String ?: return Outcome.Failure("The answer of $VENDOR could not be read.")

        return Outcome.Success(HeardPiece(text, languageOf(answer)))
    }

    /** The first of the languages of the answer that the app knows; the list is empty when the service is not sure. */
    private fun languageOf(answer: Map<*, *>): Language? {
        val named = answer["languages"] as? List<*> ?: return null

        return named.firstNotNullOfOrNull { entry ->
            val code = (entry as? Map<*, *>)?.get("code") as? String

            Language.Supported.firstOrNull { it.code == code?.substringBefore('-') }
        }
    }

    companion object {
        const val BASE_URL = "https://api.openai.com"
        const val MODEL = "gpt-transcribe"
        const val MISSING_KEY = "Enter your OpenAI API key to write down speech online."

        private const val VENDOR = "OpenAI"
        private const val NO_CREDIT = "insufficient_quota"
    }
}
