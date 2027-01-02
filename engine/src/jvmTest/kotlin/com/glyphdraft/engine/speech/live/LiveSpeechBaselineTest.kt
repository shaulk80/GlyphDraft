package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.speech.Recording
import com.glyphdraft.engine.speech.Signals
import com.glyphdraft.engine.speech.SpeechClips
import com.glyphdraft.engine.speech.SpeechScore
import com.glyphdraft.engine.speech.fileAudioInput
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Live text with the real models, reported and never judged ([LiveRun] says what the delays are): the noisy clip of each
 * language and the clip of silence, with base, and with small where it is installed. It fails only when a step breaks.
 * The table goes to `build/reports/speech/live.md`; compare it with decision 0079.
 *
 * By hand, for long files: `GLYPHDRAFT_LIVE_SPEECH` names audio files, separated by the path separator, as
 * `GLYPHDRAFT_LONG_SPEECH` does; `GLYPHDRAFT_LIVE_SPEECH_MODEL` is the model to begin with (`speech-small` if not set) and
 * `GLYPHDRAFT_LIVE_SPEECH_SLOWER` (for example 2) counts each reading so many times; with any
 * `GLYPHDRAFT_LIVE_SPEECH_STAYS` the model is kept, however slow. The table then goes to `live-long.md`, each text to
 * `live-<file>.txt` beside it and the seconds of each reading to `live-<file>-readings.txt`.
 */
class LiveSpeechBaselineTest {
    private val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))

    @Test
    fun reportTheNoisyClips() {
        val catalog = installed() ?: return

        val clips = SpeechClips.loadAll().filter { it.recording == Recording.NOISY || it.recording == Recording.SILENCE }
        val run = LiveRun(OnDeviceLiveRecognizer(catalog, ::print))
        val rows =
            listOf(SpeechManifest.BASE, SpeechManifest.SMALL).filter { it in catalog.installedPackIds.value }.flatMap { model ->
                clips.map { clip ->
                    val report = run.of(samplesOf(clip.audio), clip.language, model)
                    rowOf(model, clip.audio, clip.language ?: Language.English, report)
                }
            }

        write("live.md", "## Live text: error in percent and delay on this computer, language given", rows)
    }

    @Test
    fun reportLongFiles() {
        val files = setting("").split(File.pathSeparator).filter { it.isNotBlank() }.map { File(it) }
        if (files.isEmpty()) {
            return
        }

        val catalog = assertNotNull(installed(), "the models are not in ${TestModels.modelsFolder()}")
        val model = setting("_MODEL").ifBlank { SpeechManifest.SMALL }
        val slower = setting("_SLOWER").ifBlank { "1" }.toDouble()
        val run = LiveRun(OnDeviceLiveRecognizer(catalog, ::print), slower, stays = setting("_STAYS").isNotBlank())
        val rows =
            files.map { file ->
                val language = Language.Supported.firstOrNull { it.code == file.name.substringBefore('-') } ?: Language.English
                val report = run.of(samplesOf(file), language, model)
                File(reports, "live-${file.name}.txt").writeText(report.state.text, Charsets.UTF_8)
                File(reports, "live-${file.name}-readings.txt").writeText(report.readings.joinToString("\n"), Charsets.UTF_8)
                rowOf(model, file, language, report).also { println(it) }
            }

        write("live-long.md", "## Live text, long files, each reading counted $slower times", rows)
    }

    /** The recognizer as the app gets it, on the real clock: the models load while the sound already comes. */
    @Test
    fun theRecognizerOfTheAppWritesWhileItHears() {
        val catalog = installed() ?: return
        val samples = samplesOf(File(SpeechClips.repositoryFolder, "en-s01.wav"))
        val speech = OnDeviceLiveRecognizer(catalog, ::print).start(language = null, model = SpeechManifest.BASE)

        runBlocking {
            for (from in samples.indices step PIECE) {
                speech.hear(samples.copyOfRange(from, minOf(samples.size, from + PIECE)))
                delay(PIECE * 1000L / AudioSamples.SAMPLE_RATE)
            }
            speech.hear(FloatArray(3 * AudioSamples.SAMPLE_RATE))
            val state =
                withTimeout(2.minutes) {
                    speech.state.first { state -> state.problem != null || state.segments.isNotEmpty() && state.segments.all { it.isFinished } }
                }
            speech.stop()

            assertNull(state.problem)
            assertEquals(Language.English, state.language)
            println("live, on the clock: ${state.text}")
        }
    }

    private fun installed(): FileModelCatalog? =
        TestModels.catalogWith("LiveSpeechBaselineTest", setOf(SpeechManifest.BASE, SpeechManifest.VOICE_DETECTOR))

    private fun setting(name: String): String = System.getenv("GLYPHDRAFT_LIVE_SPEECH$name").orEmpty()

    private fun print(message: String, cause: Throwable?) {
        println("$message ${cause?.toString().orEmpty()}")
    }

    private fun samplesOf(file: File): FloatArray =
        assertIs<Outcome.Success<AudioSamples>>(JvmAudioDecoder().open(fileAudioInput(file)), file.path).value.use { Signals.readAll(it) }

    private fun rowOf(model: String, file: File, language: Language, report: LiveReport): String {
        val expected = File(file.parentFile, "${file.nameWithoutExtension}.txt")
        val text = report.state.text
        val error =
            when {
                text.isEmpty() -> "no text"
                expected.isFile -> MarkdownTable.number(score.errorRate(language, expected.readText(Charsets.UTF_8), text) * 100)
                else -> "text of ${text.length} characters"
            }

        return MarkdownTable.row(model, file.nameWithoutExtension, error, *report.cells.toTypedArray())
    }

    private fun write(name: String, title: String, rows: List<String>) {
        val header = listOf("model", "clip", "error") + LiveReport.HEADER
        val lines = listOf(title, "", MarkdownTable.row(*header.toTypedArray()), MarkdownTable.row(*Array(header.size) { "---" })) + rows
        reports.mkdirs()
        File(reports, name).writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        println(lines.joinToString("\n"))
    }

    private companion object {
        /** 0.1 s, as the recorder gives it. */
        const val PIECE = AudioSamples.SAMPLE_RATE / 10
        val reports = File("build/reports/speech")
    }
}
