package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineTranslator

/** The provider list for translation (decision 0045): every online translator the app offers. Claude only for now. */
object OnlineTranslatorList {
    /** The same id as [OnlineReaderList.Anthropic], so one API key serves both. The data terms are those of the reader. */
    val Anthropic =
        OnlineTranslator(
            id = OnlineReaderList.Anthropic.id,
            name = "Claude (Anthropic)",
            models = OnlineModels(ClaudeModels.Haiku, listOf(ClaudeModels.Sonnet, ClaudeModels.Opus)),
            termsUrl = OnlineReaderList.Anthropic.termsUrl,
            dataUse =
                "The text is sent to Anthropic and translated with your own API key, which is billed for it. Anthropic " +
                    "does not keep the text by default and does not train its models on it without your permission. " +
                    "What its safety systems flag may be kept for up to 2 years.",
        )

    val all: List<OnlineTranslator> = listOf(Anthropic)
}
