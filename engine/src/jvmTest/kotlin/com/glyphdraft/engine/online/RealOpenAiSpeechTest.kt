package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.speech.SpeechClips
import com.glyphdraft.engine.speech.SpeechScore
import com.glyphdraft.engine.speech.fileAudioInput
import java.io.File
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.time.TimeSource
import kotlinx.coroutines.runBlocking

/**
 * Sends audio to the real transcription service of OpenAI with the app's recognizer and prints what it heard with the
 * error of each file. Costs money (0.27 US dollars for an hour of audio at the list price of 2026-12-12; the default, one
 * fixture clip per language, well under a cent), so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealOpenAiSpeechTest*" --rerun`
 * with the key in `OPENAI_API_KEY`. `GLYPHDRAFT_ONLINE_SPEECH` names files to send instead (separated by the path
 * separator), with the language at the start of the name and the spoken text in a `.txt` beside each, as for
 * `LongSpeechTest`; never a recording of a person without their word. Quality never fails the test. After a change to
 * the request, the pieces or the levelling, run it on a long file with quiet and loud speech (decision 0050).
 */
class RealOpenAiSpeechTest {
    private val key = System.getenv("OPENAI_API_KEY")

    @Test
    fun theFilesAreWrittenDown() {
        if (System.getenv("GLYPHDRAFT_ONLINE_TESTS") != "1" || key.isNullOrBlank()) {
            println("RealOpenAiSpeechTest: skipped; it needs GLYPHDRAFT_ONLINE_TESTS=1 and OPENAI_API_KEY.")

            return
        }

        val named = System.getenv("GLYPHDRAFT_ONLINE_SPEECH").orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }
        if (named.isEmpty()) {
            // Without a language: what the service detects is shown too.
            SpeechClips.load(SpeechClips.repositoryFolder)
                .filter { it.language != null }
                .distinctBy { it.language }
                .forEach { hear(it.audio, it.language, hint = null) }
        } else {
            named.map { File(it) }.forEach { file ->
                val language = Language.Supported.firstOrNull { it.code == file.name.substringBefore('-') }
                hear(file, language, hint = language)
            }
        }
    }

    private fun hear(file: File, language: Language?, hint: Language?) {
        val recognizer = openAiSpeechRecognizer(EnvironmentKey(key), JvmAudioDecoder())
        val started = TimeSource.Monotonic.markNow()
        val outcome = runBlocking { recognizer.recognize(fileAudioInput(file), hint) }
        val result = assertIs<Outcome.Success<RecognitionResult>>(outcome, "${file.name}: $outcome").value

        println("RealOpenAiSpeechTest: ${file.name}, ${result.language.code}, ${started.elapsedNow()}.${errorOf(file, language, result.text)}")
        println(result.text)
    }

    private fun errorOf(file: File, language: Language?, text: String): String {
        val expected = File(file.parentFile, "${file.nameWithoutExtension}.txt")
        if (language == null || !expected.isFile) {
            return ""
        }

        val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))

        return " Error %.1f %%.".format(score.errorRate(language, expected.readText(Charsets.UTF_8), text) * 100)
    }
}
