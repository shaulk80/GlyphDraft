package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader

/** The provider list (decision 0022): every online reader the app offers, each with an engine for each model. */
object OnlineReaderList {
    /** Read by [AnthropicOcrEngine]. The data terms are those of Anthropic's documentation on 2026-11-29. */
    val Anthropic =
        OnlineReader(
            id = "anthropic",
            name = "Claude (Anthropic)",
            models = OnlineModels(ClaudeModels.Opus, listOf(ClaudeModels.Sonnet, ClaudeModels.Haiku)),
            termsUrl = "https://www.anthropic.com/legal/commercial-terms",
            dataUse =
                "The image is sent to Anthropic and read with your own API key, which is billed for it. Anthropic does " +
                    "not keep the image or the text by default and does not train its models on them without your " +
                    "permission. What its safety systems flag may be kept for up to 2 years. If a request is declined, " +
                    "another Claude model may read the image.",
        )

    val all: List<OnlineReader> = listOf(Anthropic)
}
