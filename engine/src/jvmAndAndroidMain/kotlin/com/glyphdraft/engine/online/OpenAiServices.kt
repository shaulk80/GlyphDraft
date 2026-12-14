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
 * The online [OcrEngine] of OpenAI: the Responses API with the user's own key (decision 0052). What is given to it
 * leaves the device, so the caller asks for consent first.
 */
fun openAiOcrEngine(
    decoder: ImageDecoder,
    encoder: JpegEncoder,
    keys: ApiKeyStore,
    languageDetector: LanguageDetector,
    baseUrl: String = OpenAiApi.BASE_URL,
    model: OnlineModel = OnlineReaderList.OpenAi.models.default,
): OcrEngine = OnlineOcrEngine(decoder, encoder, languageDetector, OpenAiReadingService(keys, baseUrl, model))

/**
 * The online [Translator] of OpenAI: the Responses API with the user's own key (decision 0052). What is given to it
 * leaves the device, so the caller asks for consent first.
 */
fun openAiTranslator(
    keys: ApiKeyStore,
    baseUrl: String = OpenAiApi.BASE_URL,
    model: OnlineModel = OnlineTranslatorList.OpenAi.models.default,
): Translator = OnlineTextTranslator(OpenAiTranslatingService(keys, baseUrl, model))

internal class OpenAiReadingService(
    keys: ApiKeyStore,
    private val baseUrl: String,
    private val model: OnlineModel,
) : ReadingService {
    override val vendor = OpenAiApi.VENDOR

    private val client = OpenAiApi.jsonClient(keys, subject = "online reader")

    override suspend fun ask(prompt: ModelPrompt, jpeg: () -> Outcome<ByteArray>): Outcome<ModelAnswer> =
        client.send(OpenAiApi.responsesUrlOf(baseUrl), MISSING_KEY) { jpeg().map { OpenAiMessages.readingRequest(model, prompt, it) } }
            .flatMap { body -> OpenAiMessages.answerOf(body, model) { readingProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your OpenAI API key to read online."
    }
}

internal class OpenAiTranslatingService(
    keys: ApiKeyStore,
    private val baseUrl: String,
    private val model: OnlineModel,
) : TranslatingService {
    override val vendor = OpenAiApi.VENDOR

    private val client = OpenAiApi.jsonClient(keys, subject = "online translator")

    override suspend fun ask(prompt: ModelPrompt): Outcome<ModelAnswer> =
        client.send(OpenAiApi.responsesUrlOf(baseUrl), MISSING_KEY) { Outcome.Success(OpenAiMessages.translationRequest(model, prompt)) }
            .flatMap { body -> OpenAiMessages.answerOf(body, model) { translationProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your OpenAI API key to translate online."
    }
}
