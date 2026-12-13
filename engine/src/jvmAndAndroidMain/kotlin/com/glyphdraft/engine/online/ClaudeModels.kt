package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel

/** The Claude models the apps offer, for reading and for translating, and what a request to one of them may hold. */
object ClaudeModels {
    val Haiku = OnlineModel("claude-haiku-5-5", "Haiku 5.5")
    val Sonnet = OnlineModel("claude-sonnet-5-5", "Sonnet 5.5")
    val Opus = OnlineModel("claude-opus-5-5", "Opus 5.5")

    /** Anthropic offers no server-side fallback for Haiku and rejects a request that asks for one. */
    fun hasFallback(model: OnlineModel): Boolean = model.id != Haiku.id

    /** Sonnet at low effort wrote its reasoning into some corrected readings (decision 0049). */
    fun readingEffort(model: OnlineModel): String = if (model.id == Sonnet.id) "medium" else "low"

    /** As [answeredModelName]; a fallback answers with another of these. */
    fun nameOfAnswer(answeredId: String?, asked: OnlineModel): String =
        answeredModelName(answeredId, asked, listOf(Haiku, Sonnet, Opus))
}
