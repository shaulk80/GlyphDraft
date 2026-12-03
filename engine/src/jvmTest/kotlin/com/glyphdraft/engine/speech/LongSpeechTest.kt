package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.TestModels
import java.io.File
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Long files and files that fail, with the real models, by hand only: it reports, and fails only when a long file is not
 * read, progress goes backwards or Cancel does not end the work.
 *
 * - `GLYPHDRAFT_LONG_SPEECH`: audio files, separated by the path separator. A `.txt` beside a file is the text spoken in
 *   it, and the error is then reported. The language is the start of the name (`ru-10min.wav`), English otherwise.
 *   Cancel is tried on the first.
 * - `GLYPHDRAFT_FAILING_SPEECH`: a folder whose every file is given to the recognizer.
 * - `GLYPHDRAFT_LONG_SPEECH_MODEL`: `speech-base` (the default) or `speech-small`.
 *
 * Make the files with `PrepareSpeech.java --join`; the report goes to `build/reports/speech/long.md`, what was read in a
 * long file to `long-<file>.txt` beside it.
 */
class LongSpeechTest {
    private val lines = ArrayList<String>()

    @Test
    fun reportLongAndFailingFiles() {
        val long = System.getenv(LONG).orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }.map { File(it) }
        val failing = System.getenv(FAILING)?.takeIf { it.isNotBlank() }?.let { File(it) }
        if (long.isEmpty() && failing == null) {
            return
        }

        val model = System.getenv(MODEL)?.takeIf { it.isNotBlank() } ?: SpeechManifest.BASE
        val catalog = FileModelCatalog(SpeechManifest.packs.filter { it.pack.id == model }, TestModels.modelsFolder())
        assertTrue(model in catalog.installedPackIds.value, "$model is not in ${TestModels.modelsFolder()}")
        val recognizer = OnDeviceSpeechRecognizer(catalog, JvmAudioDecoder())

        reportFolder.mkdirs()
        line("## Long and failing files, $model")
        long.forEach { readWhole(recognizer, it) }
        // Once is enough: Cancel does not depend on the file.
        long.firstOrNull()?.let { cancelHalfWay(recognizer, it) }
        failing?.listFiles()?.sortedBy { it.name }?.forEach { answer(recognizer, it) }

        File(reportFolder, "long.md").writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
    }

    private fun readWhole(recognizer: OnDeviceSpeechRecognizer, file: File) {
        val reports = ArrayList<SpeechProgress>()
        val started = TimeSource.Monotonic.markNow()
        val outcome = runBlocking { recognizer.recognize(fileAudioInput(file), languageOf(file)) { reports.add(it) } }
        val taken = started.elapsedNow()
        val result = assertIs<Outcome.Success<RecognitionResult>>(outcome, "${file.name}: $outcome").value

        assertTrue(reports.zipWithNext().all { (a, b) -> a.done <= b.done }, "${file.name}: progress went backwards")
        val longestStep = reports.zipWithNext().maxOfOrNull { (a, b) -> b.done - a.done }
        line("${file.name}: ${reports.last().done} of audio in $taken, ${reports.size} progress reports (largest step $longestStep).")
        line("${file.name}: declared ${reports.first().total}, ${result.text.length} characters.${errorOf(file, result.text)}")
        File(reportFolder, "long-${file.name}.txt").writeText(result.text, Charsets.UTF_8)
    }

    private fun errorOf(file: File, text: String): String {
        val expected = File(file.parentFile, "${file.nameWithoutExtension}.txt")
        if (!expected.isFile) {
            return ""
        }

        val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))
        val error = score.errorRate(languageOf(file), expected.readText(Charsets.UTF_8), text)

        return " Word error %.1f %%.".format(error * 100)
    }

    private fun cancelHalfWay(recognizer: OnDeviceSpeechRecognizer, file: File) {
        runBlocking {
            val halfWay = CompletableDeferred<Unit>()
            val work =
                async(Dispatchers.Default) {
                    recognizer.recognize(fileAudioInput(file), languageOf(file)) { progress ->
                        val total = progress.total
                        if (total != null && progress.done >= total / 2) {
                            halfWay.complete(Unit)
                        }
                    }
                }
            // A file shorter than it says would otherwise be waited for until the time limit.
            work.invokeOnCompletion { halfWay.complete(Unit) }
            withTimeout(TIME_LIMIT) { halfWay.await() }
            assertTrue(work.isActive, "${file.name}: the work ended before Cancel was asked for")

            val asked = TimeSource.Monotonic.markNow()
            withTimeout(TIME_LIMIT) { work.cancelAndJoin() }

            line("${file.name}: cancelled half way, ended after ${asked.elapsedNow()}.")
        }
    }

    private fun answer(recognizer: OnDeviceSpeechRecognizer, file: File) {
        val outcome = runBlocking { recognizer.recognize(fileAudioInput(file), languageOf(file)) }
        val answer =
            when (outcome) {
                is Outcome.Failure -> "refused: ${outcome.message}"
                is Outcome.Success -> if (outcome.value.text.isEmpty()) "no text" else "text: ${outcome.value.text.take(SHOWN)}"
            }

        line("${file.name}: $answer")
    }

    /** The language of `<code>-<anything>`, for example `ru-10min.wav`; English for any other name. */
    private fun languageOf(file: File): Language =
        Language.Supported.firstOrNull { it.code == file.name.substringBefore('-') } ?: Language.English

    private fun line(text: String) {
        lines.add(text)
        println(text)
    }

    private companion object {
        const val LONG = "GLYPHDRAFT_LONG_SPEECH"
        const val FAILING = "GLYPHDRAFT_FAILING_SPEECH"
        const val MODEL = "GLYPHDRAFT_LONG_SPEECH_MODEL"
        const val SHOWN = 100
        val TIME_LIMIT = 1.hours
        val reportFolder = File("build/reports/speech")
    }
}
