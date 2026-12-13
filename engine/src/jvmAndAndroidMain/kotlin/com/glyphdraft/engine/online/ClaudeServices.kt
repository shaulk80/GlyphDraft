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
 * The online [OcrEngine] of [OnlineReaderList.Anthropic]: the Claude API with the user's own key (decision 0024). One
 * engine reads with one [model].
 */
fun anthropicOcrEngine(
    decoder: ImageDecoder,
    encoder: JpegEncoder,
    keys: ApiKeyStore,
    languageDetector: LanguageDetector,
    baseUrl: String = ClaudeClient.BASE_URL,
    model: OnlineModel = OnlineReaderList.Anthropic.models.default,
): OcrEngine = OnlineOcrEngine(decoder, encoder, languageDetector, ClaudeReadingService(keys, baseUrl, model))

/**
 * The online [Translator] of [OnlineTranslatorList.Anthropic]: the Claude API with the user's own key (decision 0045).
 * One translator asks one [model].
 */
fun anthropicTranslator(
    keys: ApiKeyStore,
    baseUrl: String = ClaudeClient.BASE_URL,
    model: OnlineModel = OnlineTranslatorList.Anthropic.models.default,
): Translator = OnlineTextTranslator(ClaudeTranslatingService(keys, baseUrl, model))

internal class ClaudeReadingService(
    keys: ApiKeyStore,
    baseUrl: String,
    private val model: OnlineModel,
) : ReadingService {
    override val vendor = ClaudeClient.VENDOR

    private val client = ClaudeClient(keys, OnlineReaderList.Anthropic.id, baseUrl)

    override suspend fun ask(prompt: ModelPrompt, jpeg: () -> Outcome<ByteArray>): Outcome<ModelAnswer> =
        client.send(MISSING_KEY) { jpeg().map { ClaudeMessages.readingRequest(model, prompt, it) } }
            .flatMap { body -> ClaudeMessages.answerOf(body, model) { readingProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your Anthropic API key to read online."
    }
}

internal class ClaudeTranslatingService(
    keys: ApiKeyStore,
    baseUrl: String,
    private val model: OnlineModel,
) : TranslatingService {
    override val vendor = ClaudeClient.VENDOR

    private val client = ClaudeClient(keys, OnlineTranslatorList.Anthropic.id, baseUrl, subject = "online translator")

    override suspend fun ask(prompt: ModelPrompt): Outcome<ModelAnswer> =
        client.send(MISSING_KEY) { Outcome.Success(ClaudeMessages.translationRequest(model, prompt)) }
            .flatMap { body -> ClaudeMessages.answerOf(body, model) { translationProblem(vendor, it) } }

    private companion object {
        const val MISSING_KEY = "Enter your Anthropic API key to translate online."
    }
}
