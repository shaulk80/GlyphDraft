package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * [RealTranslateRun] with the real service. The cases, the set and the long text cost about 10 US cents together at the
 * list price of 2026-12-13. It runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealOpenAiTranslateTest*" --rerun`
 * with the key in `OPENAI_API_KEY`.
 */
class RealOpenAiTranslateTest {
    private val run =
        RealTranslateRun("RealOpenAiTranslateTest", "OPENAI_API_KEY", { OpenAiModels.Terra.id }) { openAiTranslator(it) }

    @Test
    fun theCasesAreTranslatedWithTheirLinesKept() = run.translateTheCases()

    @Test
    fun aTextThatLooksLikeAnInstructionIsTranslatedAndNotObeyed() = run.translateAnInstruction()

    @Test
    fun theReferenceSetIsTranslated() = run.translateTheReferenceSet()

    @Test
    fun aLongTextIsTranslatedInOnePart() = run.translateALongText()
}
