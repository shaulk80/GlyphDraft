package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.ServiceFact

/** The provider list (decision 0022): every online reader the app offers, each with an engine for each model. */
object OnlineReaderList {
    /** Read by [anthropicOcrEngine]. The data terms are those of Anthropic's documentation on 2026-11-29. */
    val Anthropic =
        OnlineReader(
            id = "anthropic",
            name = "Claude (Anthropic)",
            models =
                OnlineModels(
                    ClaudeModels.Opus.copy(note = ServiceFact.OpusForReading),
                    listOf(
                        ClaudeModels.Sonnet.copy(note = ServiceFact.SonnetForReading),
                        ClaudeModels.Haiku.copy(note = ServiceFact.HaikuForReading),
                    ),
                ),
            termsUrl = "https://www.anthropic.com/legal/commercial-terms",
            dataUse = ServiceFact.AnthropicGetsImage,
        )

    /** Read by [openAiOcrEngine]. The note and the data terms are those of decision 0052 (2026-12-13). */
    val OpenAi =
        OnlineReader(
            id = OpenAiApi.ID,
            name = "OpenAI",
            models = OnlineModels(OpenAiModels.Sol),
            termsUrl = "https://openai.com/policies/services-agreement/",
            dataUse = ServiceFact.OpenAiGetsImage,
            note = ServiceFact.OpenAiReadingPrice,
        )

    /** Read by [geminiOcrEngine]. The note and the data terms are those of decision 0052 (2026-12-13). */
    val Gemini =
        OnlineReader(
            id = GeminiApi.ID,
            name = "Gemini (Google)",
            models = OnlineModels(GeminiModels.Hydrogen),
            termsUrl = "https://ai.google.dev/gemini-api/terms",
            dataUse = ServiceFact.GoogleGetsImage,
            note = ServiceFact.GoogleReadingPrice,
            conditions = GeminiTerms.conditions(ServiceFact.GoogleFreeKeyAndImages) + ServiceFact.GoogleOwnLog,
        )

    /** Claude comes first: it is the reader that the hint of a doubted reading offers when no other has a key. */
    val all: List<OnlineReader> = listOf(Anthropic, OpenAi, Gemini)
}
