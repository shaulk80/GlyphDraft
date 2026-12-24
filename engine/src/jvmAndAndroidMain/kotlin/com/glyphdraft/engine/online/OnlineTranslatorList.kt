package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.ServiceFact

/** The provider list for translation (decision 0045): every online translator the app offers. */
object OnlineTranslatorList {
    /** The same id as [OnlineReaderList.Anthropic], so one API key serves both. The data terms are those of the reader. */
    val Anthropic =
        OnlineTranslator(
            id = OnlineReaderList.Anthropic.id,
            name = "Claude (Anthropic)",
            models =
                OnlineModels(
                    ClaudeModels.Haiku.copy(note = ServiceFact.HaikuForTranslation),
                    listOf(
                        ClaudeModels.Sonnet.copy(note = ServiceFact.SonnetForTranslation),
                        ClaudeModels.Opus.copy(note = ServiceFact.OpusForTranslation),
                    ),
                ),
            termsUrl = OnlineReaderList.Anthropic.termsUrl,
            dataUse = ServiceFact.AnthropicGetsText,
        )

    /** The same id as [OnlineReaderList.OpenAi]. The note and the data terms are those of decision 0052. */
    val OpenAi =
        OnlineTranslator(
            id = OnlineReaderList.OpenAi.id,
            name = OnlineReaderList.OpenAi.name,
            models = OnlineModels(OpenAiModels.Terra),
            termsUrl = OnlineReaderList.OpenAi.termsUrl,
            dataUse = ServiceFact.OpenAiGetsText,
            note = ServiceFact.OpenAiTranslationPrice,
        )

    /** The same id as [OnlineReaderList.Gemini]. The note and the data terms are those of decision 0052. */
    val Gemini =
        OnlineTranslator(
            id = OnlineReaderList.Gemini.id,
            name = OnlineReaderList.Gemini.name,
            models = OnlineModels(GeminiModels.Hydrogen),
            termsUrl = OnlineReaderList.Gemini.termsUrl,
            dataUse = ServiceFact.GoogleGetsText,
            note = ServiceFact.GoogleTranslationPrice,
            conditions = GeminiTerms.conditions(ServiceFact.GoogleFreeKeyAndText) + ServiceFact.GoogleOwnLog,
        )

    val all: List<OnlineTranslator> = listOf(Anthropic, OpenAi, Gemini)
}
