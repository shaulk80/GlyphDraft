package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * [RealTranslateRun] with the real service. The cases, the set and the long text cost about 35 US cents together at the
 * list price of 2026-12-13; an unpaid key costs none, but Google may train on what is sent. It runs only when asked,
 * never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealGeminiTranslateTest*" --rerun`
 * with the key in `GEMINI_API_KEY`.
 */
class RealGeminiTranslateTest {
    private val run =
        RealTranslateRun("RealGeminiTranslateTest", "GEMINI_API_KEY", { GeminiModels.Hydrogen.id }) { geminiTranslator(it) }

    @Test
    fun theCasesAreTranslatedWithTheirLinesKept() = run.translateTheCases()

    @Test
    fun aTextThatLooksLikeAnInstructionIsTranslatedAndNotObeyed() = run.translateAnInstruction()

    @Test
    fun theReferenceSetIsTranslated() = run.translateTheReferenceSet()

    @Test
    fun aLongTextIsTranslatedInOnePart() = run.translateALongText()
}
