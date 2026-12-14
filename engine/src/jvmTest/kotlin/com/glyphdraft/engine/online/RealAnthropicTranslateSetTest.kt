package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * The reference set (`src/test/resources/translation`, 30 sentences) and one long text of [RealTranslateRun] with the
 * real Claude API. Costs money (under a cent a model with Haiku, about half a dollar with Opus at the list price of
 * 2026-12-11), so it runs only when asked, never on CI: `GLYPHDRAFT_ONLINE_TESTS=1` with the key in `CLAUDE_API_KEY` and
 * the folder in `GLYPHDRAFT_ONLINE_SET`; `GLYPHDRAFT_ONLINE_MODEL` names another model than the default.
 */
class RealAnthropicTranslateSetTest {
    private val model by lazy { onlineTestModel(OnlineTranslatorList.Anthropic.models) }
    private val run =
        RealTranslateRun("RealAnthropicTranslateSetTest", "CLAUDE_API_KEY", { model.id }) { keys ->
            anthropicTranslator(keys, onlineTestBaseUrl(), model)
        }

    @Test
    fun theReferenceSetIsTranslated() = run.translateTheReferenceSet()

    @Test
    fun aLongTextIsTranslatedInOnePart() = run.translateALongText()
}
