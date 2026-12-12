package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * [RealSpeechRun] with the real Gemini API. A paid key is billed (0.19 US dollars for an hour of audio at the list price
 * of 2026-12-12) and an unpaid one lets Google train on what is sent and takes 300 requests a day, so it runs only when
 * asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealGeminiSpeechTest*" --rerun`
 * with the key in `GEMINI_API_KEY`. After a change to the request, the pieces or the levelling, run it on a long file
 * with quiet and loud speech (decision 0050).
 */
class RealGeminiSpeechTest {
    @Test
    fun theFilesAreWrittenDown() =
        RealSpeechRun("RealGeminiSpeechTest", "GEMINI_API_KEY") { keys, decoder -> geminiSpeechRecognizer(keys, decoder) }
            .writeDown()
}
