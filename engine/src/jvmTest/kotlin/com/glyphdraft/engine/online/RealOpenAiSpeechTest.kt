package com.glyphdraft.engine.online

import kotlin.test.Test

/**
 * [RealSpeechRun] with the real transcription service of OpenAI. Costs money (0.27 US dollars for an hour of audio at
 * the list price of 2026-12-12; the fixture clips, well under a cent), so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealOpenAiSpeechTest*" --rerun`
 * with the key in `OPENAI_API_KEY`. After a change to the request, the pieces or the levelling, run it on a long file
 * with quiet and loud speech (decision 0050).
 */
class RealOpenAiSpeechTest {
    @Test
    fun theFilesAreWrittenDown() =
        RealSpeechRun("RealOpenAiSpeechTest", "OPENAI_API_KEY") { keys, decoder -> openAiSpeechRecognizer(keys, decoder) }
            .writeDown()
}
