package com.glyphdraft.engine.online

import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import kotlin.test.Test

/**
 * [RealReadRun] with the real Claude API. Every page costs money (about 1.1 US cents at the list price of 2026-11-29,
 * 1.7 with the correction), so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealAnthropicReadTest*"`
 * with the key in `CLAUDE_API_KEY`. The prices are those of the default model; `GLYPHDRAFT_ONLINE_MODEL` names another
 * one by its id.
 */
class RealAnthropicReadTest {
    private val run =
        RealReadRun("RealAnthropicReadTest", "CLAUDE_API_KEY") { keys ->
            val model = onlineTestModel(OnlineReaderList.Anthropic.models)
            anthropicOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), keys, TextLanguageDetector(), onlineTestBaseUrl(), model)
        }

    @Test
    fun thePagesAreReadAndTheirErrorRatesPrinted() = run.readPages()

    @Test
    fun picturesWithoutTextGiveNoText() = run.readPicturesWithoutText()
}
