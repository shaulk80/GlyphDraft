package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Translator
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.ocr.ImageDecoder

/**
 * The online [OcrEngine] of Gemini: `generateContent` with the user's own key (decision 0052). What is given to it
 * leaves the device, so the caller asks for consent first.
 */
fun geminiOcrEngine(
    decoder: ImageDecoder,
    encoder: JpegEncoder,
    keys: ApiKeyStore,
    languageDetector: LanguageDetector,
    baseUrl: String = GeminiApi.BASE_URL,
    model: OnlineModel = OnlineReaderList.Gemini.models.default,
): OcrEngine = OnlineOcrEngine(decoder, encoder, languageDetector, GeminiReadingService(keys, baseUrl, model))

/**
 * The online [Translator] of Gemini: `generateContent` with the user's own key (decision 0052). What is given to it
 * leaves the device, so the caller asks for consent first.
 */
fun geminiTranslator(
    keys: ApiKeyStore,
    baseUrl: String = GeminiApi.BASE_URL,
    model: OnlineModel = OnlineTranslatorList.Gemini.models.default,
): Translator = OnlineTextTranslator(GeminiTranslatingService(keys, baseUrl, model))

internal class GeminiReadingService(
    keys: ApiKeyStore,
    private val baseUrl: String,
    private val model: OnlineModel,
) : ReadingService {
    override val vendor = GeminiApi.VENDOR

    private val client = GeminiApi.jsonClient(keys, subject = "online reader")

    override suspend fun ask(prompt: ModelPrompt, jpeg: () -> Outcome<ByteArray>): Outcome<ModelAnswer> =
        client.send(GeminiApi.urlOf(baseUrl, model.id), MISSING_KEY) { jpeg().map { GeminiMessages.readingRequest(prompt, it) } }
            .flatMap { body -> GeminiMessages.answerOf(body, model) { readingProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your Gemini API key to read online."
    }
}

internal class GeminiTranslatingService(
    keys: ApiKeyStore,
    private val baseUrl: String,
    private val model: OnlineModel,
) : TranslatingService {
    override val vendor = GeminiApi.VENDOR

    private val client = GeminiApi.jsonClient(keys, subject = "online translator")

    override suspend fun ask(prompt: ModelPrompt): Outcome<ModelAnswer> =
        client.send(GeminiApi.urlOf(baseUrl, model.id), MISSING_KEY) { Outcome.Success(GeminiMessages.translationRequest(prompt)) }
            .flatMap { body -> GeminiMessages.answerOf(body, model) { translationProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your Gemini API key to translate online."
    }
}
