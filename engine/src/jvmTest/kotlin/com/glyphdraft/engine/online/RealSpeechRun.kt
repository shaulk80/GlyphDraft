package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.speech.SpeechClips
import com.glyphdraft.engine.speech.SpeechScore
import com.glyphdraft.engine.speech.fileAudioInput
import java.io.File
import kotlin.test.assertIs
import kotlin.time.TimeSource
import kotlinx.coroutines.runBlocking

/**
 * Sends audio to a real service with the app's recognizer and prints what it heard with the error of each file. It does
 * so only with `GLYPHDRAFT_ONLINE_TESTS=1` and the key in [keyVariable]. Without `GLYPHDRAFT_ONLINE_SPEECH` it sends one
 * fixture clip per language; that variable names files to send instead (separated by the path separator), with the
 * language at the start of the name and the spoken text in a `.txt` beside each, as for `LongSpeechTest`; never a
 * recording of a person without their word. Quality never fails the test.
 */
internal class RealSpeechRun(
    private val test: String,
    private val keyVariable: String,
    private val recognizerOf: (ApiKeyStore, AudioDecoder) -> SpeechRecognizer,
) {
    private val key = System.getenv(keyVariable)

    fun writeDown() {
        if (System.getenv("GLYPHDRAFT_ONLINE_TESTS") != "1" || key.isNullOrBlank()) {
            println("$test: skipped; it needs GLYPHDRAFT_ONLINE_TESTS=1 and $keyVariable.")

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
        val recognizer = recognizerOf(EnvironmentKey(key), JvmAudioDecoder())
        val started = TimeSource.Monotonic.markNow()
        val outcome = runBlocking { recognizer.recognize(fileAudioInput(file), hint) }
        val result = assertIs<Outcome.Success<RecognitionResult>>(outcome, "${file.name}: $outcome").value

        println("$test: ${file.name}, ${result.language.code}, ${started.elapsedNow()}.${errorOf(file, language, result.text)}")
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
