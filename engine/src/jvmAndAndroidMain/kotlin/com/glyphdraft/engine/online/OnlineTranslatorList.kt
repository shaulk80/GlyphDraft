package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineTranslator

/** The provider list for translation (decision 0045): every online translator the app offers. */
object OnlineTranslatorList {
    /** The same id as [OnlineReaderList.Anthropic], so one API key serves both. The data terms are those of the reader. */
    val Anthropic =
        OnlineTranslator(
            id = OnlineReaderList.Anthropic.id,
            name = "Claude (Anthropic)",
            models =
                OnlineModels(
                    ClaudeModels.Haiku.copy(note = "Good for everyday text. Costs the least."),
                    listOf(
                        ClaudeModels.Sonnet.copy(note = "A little better than Haiku in some languages. Costs much more."),
                        ClaudeModels.Opus.copy(note = "About as good as Sonnet. Costs the most."),
                    ),
                ),
            termsUrl = OnlineReaderList.Anthropic.termsUrl,
            dataUse =
                "The text is sent to Anthropic and translated with your own API key, which is billed for it. Anthropic " +
                    "does not keep the text by default and does not train its models on it without your permission. " +
                    "What its safety systems flag may be kept for up to 2 years. If a request is declined, another Claude " +
                    "model may translate the text.",
        )

    /** The same id as [OnlineReaderList.OpenAi]. The note and the data terms are those of decision 0052. */
    val OpenAi =
        OnlineTranslator(
            id = OnlineReaderList.OpenAi.id,
            name = OnlineReaderList.OpenAi.name,
            models = OnlineModels(OpenAiModels.Terra),
            termsUrl = OnlineReaderList.OpenAi.termsUrl,
            dataUse =
                "The text is sent to OpenAI and translated with your own API key, which is billed for it. OpenAI does " +
                    "not train its models on it unless you opt in. The app asks OpenAI not to store the request; what " +
                    "it logs to detect abuse may be kept for up to 30 days.",
            note = "About 1.7 US cents for 9,000 characters into Hebrew in our test, paid with your OpenAI key.",
        )

    /** The same id as [OnlineReaderList.Gemini]. The note and the data terms are those of decision 0052. */
    val Gemini =
        OnlineTranslator(
            id = OnlineReaderList.Gemini.id,
            name = OnlineReaderList.Gemini.name,
            models = OnlineModels(GeminiModels.Hydrogen),
            termsUrl = OnlineReaderList.Gemini.termsUrl,
            dataUse =
                "The text is sent to Google and translated with your own API key. With a paid key Google does not train " +
                    "its models on it and keeps it for a limited time to detect abuse (55 days).",
            note = "About 4 US cents for 9,000 characters into Hebrew in our test, with a paid key.",
            conditions = GeminiTerms.conditions("your text and its translation") + GeminiTerms.OWN_LOG,
        )

    val all: List<OnlineTranslator> = listOf(Anthropic, OpenAi, Gemini)
}
