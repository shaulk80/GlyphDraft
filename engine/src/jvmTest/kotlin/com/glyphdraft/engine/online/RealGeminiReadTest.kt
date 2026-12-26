package com.glyphdraft.engine.online

import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import kotlin.test.Test

/**
 * [RealReadRun] with the real service. Every page costs money (about 0.5 US cents at the list price of 2026-12-13; an unpaid key costs none, but Google
 * may train on what is sent),
 * so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealGeminiReadTest*" --rerun`
 * with the key in `GEMINI_API_KEY`.
 */
class RealGeminiReadTest {
    private val run =
        RealReadRun("RealGeminiReadTest", "GEMINI_API_KEY") { keys ->
            geminiOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), keys, TextLanguageDetector())
        }

    @Test
    fun thePagesAreReadAndTheirErrorRatesPrinted() = run.readPages()

    @Test
    fun picturesWithoutTextGiveNoText() = run.readPicturesWithoutText()
}
