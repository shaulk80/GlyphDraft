package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.speech.AudioDecoder

/**
 * The online [SpeechRecognizer] of [OnlineRecognizerList.OpenAi]: `gpt-transcribe` with the user's own key (decision
 * 0050). It costs money, and what is given to it leaves the device, so the caller asks for consent first.
 */
fun openAiSpeechRecognizer(
    keys: ApiKeyStore,
    audioDecoder: AudioDecoder,
    baseUrl: String = OpenAiApi.BASE_URL,
    languages: LanguageDetector = TextLanguageDetector(),
): SpeechRecognizer = OnlineSpeechRecognizer(audioDecoder, languages, OpenAiSpeechService(keys, baseUrl))

/**
 * The transcription endpoint of OpenAI, asked with plain HTTP (decision 0024): one multipart request for each piece of
 * audio, the chosen language as a hint.
 */
internal class OpenAiSpeechService(
    private val keys: ApiKeyStore,
    private val baseUrl: String = OpenAiApi.BASE_URL,
    private val poster: HttpPoster = HttpPoster(subject = "online speech service"),
) : SpeechService {
    override suspend fun connect(): Outcome<PieceWriter> =
        keys.usableKey(OpenAiApi.ID, OpenAiApi.VENDOR, MISSING_KEY)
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
        val headers = OpenAiApi.headers(key, body.contentType)

        return poster
            .answerBody("$baseUrl/v1/audio/transcriptions", headers, body.bytes, key, OpenAiApi::problemOf)
            .flatMap(::pieceOf)
    }

    private fun fieldsFor(languageHint: Language?): List<Pair<String, String>> {
        val model = listOf("model" to MODEL)
        if (languageHint == null) {
            return model
        }

        return model + ("languages[]" to languageHint.code)
    }

    private fun pieceOf(body: String): Outcome<HeardPiece> {
        val answer = jsonObjectOf(body)
        val text = answer?.get("text") as? String ?: return unreadableAnswer(OpenAiApi.VENDOR)

        return Outcome.Success(HeardPiece(text, languageOf(answer)))
    }

    /** The first of the languages of the answer that the app knows; the list is empty when the service is not sure. */
    private fun languageOf(answer: Map<*, *>): Language? {
        val named = answer["languages"] as? List<*> ?: return null

        return named.firstNotNullOfOrNull { appLanguageOf((it as? Map<*, *>)?.get("code") as? String) }
    }

    companion object {
        const val MODEL = "gpt-transcribe"
        const val MISSING_KEY = "Enter your OpenAI API key to write down speech online."
    }
}
