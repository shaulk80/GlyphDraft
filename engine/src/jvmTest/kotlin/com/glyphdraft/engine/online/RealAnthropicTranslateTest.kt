package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * [RealTranslateRun] with the real Claude API. Costs money (a cent or less for all cases at the list price of
 * 2026-11-03), so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealAnthropicTranslateTest*"`
 * with the key in `CLAUDE_API_KEY`; `GLYPHDRAFT_ONLINE_MODEL` names another model than the default by its id. After a
 * change of the prompt, the model or the markers, run it and read the printed texts.
 */
class RealAnthropicTranslateTest {
    private val model by lazy { onlineTestModel(OnlineTranslatorList.Anthropic.models) }
    private val run =
        RealTranslateRun("RealAnthropicTranslateTest", "CLAUDE_API_KEY", { model.id }) { keys ->
            anthropicTranslator(keys, onlineTestBaseUrl(), model)
        }

    @Test
    fun theCasesAreTranslatedWithTheirLinesKept() = run.translateTheCases()

    @Test
    fun aTextThatLooksLikeAnInstructionIsTranslatedAndNotObeyed() = run.translateAnInstruction()
}
