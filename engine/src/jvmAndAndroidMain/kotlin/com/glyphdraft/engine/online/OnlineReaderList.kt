package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader

/** The provider list (decision 0022): every online reader the app offers, each with an engine for each model. */
object OnlineReaderList {
    /** Read by [anthropicOcrEngine]. The data terms are those of Anthropic's documentation on 2026-11-29. */
    val Anthropic =
        OnlineReader(
            id = "anthropic",
            name = "Claude (Anthropic)",
            models =
                OnlineModels(
                    ClaudeModels.Opus.copy(note = "Reads handwriting best. Costs the most."),
                    listOf(
                        ClaudeModels.Sonnet.copy(note = "Weaker than Opus on handwritten Hebrew and on corrections. Costs less."),
                        ClaudeModels.Haiku.copy(note = "Costs the least. Poor on handwritten Hebrew."),
                    ),
                ),
            termsUrl = "https://www.anthropic.com/legal/commercial-terms",
            dataUse =
                "The image is sent to Anthropic and read with your own API key, which is billed for it. Anthropic does " +
                    "not keep the image or the text by default and does not train its models on them without your " +
                    "permission. What its safety systems flag may be kept for up to 2 years. If a request is declined, " +
                    "another Claude model may read the image.",
        )

    /** Read by [openAiOcrEngine]. The note and the data terms are those of decision 0052 (2026-12-13). */
    val OpenAi =
        OnlineReader(
            id = OpenAiApi.ID,
            name = "OpenAI",
            models = OnlineModels(OpenAiModels.Sol),
            termsUrl = "https://openai.com/policies/services-agreement/",
            dataUse =
                "The image is sent to OpenAI and read with your own API key, which is billed for it. OpenAI does not " +
                    "train its models on it unless you opt in. The app asks OpenAI not to store the request; what it " +
                    "logs to detect abuse may be kept for up to 30 days. An image flagged as child abuse material is " +
                    "kept for review.",
            note = "About 0.5 US cents a page, paid with your OpenAI key.",
        )

    /** Read by [geminiOcrEngine]. The note and the data terms are those of decision 0052 (2026-12-13). */
    val Gemini =
        OnlineReader(
            id = GeminiApi.ID,
            name = "Gemini (Google)",
            models = OnlineModels(GeminiModels.Hydrogen),
            termsUrl = "https://ai.google.dev/gemini-api/terms",
            dataUse =
                "The image is sent to Google and read with your own API key. With a paid key Google does not train its " +
                    "models on it and keeps it for a limited time to detect abuse (55 days).",
            note = "About 0.5 US cents a page with a paid key.",
            conditions = GeminiTerms.conditions("your image and its text") + GeminiTerms.OWN_LOG,
        )

    /** Claude comes first: it is the reader that the hint of a doubted reading offers when no other has a key. */
    val all: List<OnlineReader> = listOf(Anthropic, OpenAi, Gemini)
}
