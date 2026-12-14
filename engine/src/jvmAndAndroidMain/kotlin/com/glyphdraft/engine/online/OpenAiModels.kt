package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel

/** The OpenAI models the apps use: one for each step (decision 0052). */
object OpenAiModels {
    val Terra = OnlineModel("gpt-6.1-terra", "GPT-6.1 Terra")
    val Sol = OnlineModel("gpt-6.2-sol", "GPT-6.2 Sol")
}
