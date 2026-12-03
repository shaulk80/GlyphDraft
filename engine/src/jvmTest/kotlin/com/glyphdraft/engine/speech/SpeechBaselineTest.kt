package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelFile
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.measureTime
import kotlinx.coroutines.runBlocking

/**
 * The speech fixtures read by [OnDeviceSpeechRecognizer] with the real models: reported, never judged. It fails only
 * when a clip cannot be read at all. The tables go to `build/reports/speech/` (`baseline.md`, and `clips.md` with what
 * was read in each clip). Base is downloaded when downloads are allowed; small is measured only where it already is.
 *
 * A clip is read with the language to be detected; when another one is detected, it is read again with the language
 * given, which is what the error figure is of.
 */
class SpeechBaselineTest {
    private class Row(val model: String, val clip: SpeechClip, val error: Double, val detected: Language, val text: String)

    private val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))

    @Test
    fun theChinesePromptIsWhatItSays() {
        val catalog = TestModels.catalogWith("SpeechBaselineTest", setOf(SpeechManifest.BASE)) ?: return
        val files = SpeechManifest.filesOf(SpeechManifest.BASE)!!
        fun text(file: ModelFile) = catalog.pathOf(file).toFile().readText(Charsets.UTF_8)

        val vocabulary =
            WhisperVocabularyReader.read(text(files.vocabulary), text(files.addedTokens), text(files.generationConfig))

        val read = assertIs<Outcome.Success<WhisperVocabulary>>(vocabulary).value
        assertEquals("以下是简体中文的句子。", read.text(WindowReader.SIMPLIFIED_CHINESE.toList()))
    }

    @Test
    fun reportTheErrorOfEveryClip() {
        if (TestModels.catalogWith("SpeechBaselineTest", setOf(SpeechManifest.BASE)) == null) {
            return
        }

        val rows = ArrayList<Row>()
        val times = ArrayList<String>()
        for (id in listOf(SpeechManifest.BASE, SpeechManifest.SMALL)) {
            val catalog = FileModelCatalog(SpeechManifest.packs.filter { it.pack.id == id }, TestModels.modelsFolder())
            if (id !in catalog.installedPackIds.value) {
                times.add("$id: not installed, not measured.")
                continue
            }

            val recognizer = OnDeviceSpeechRecognizer(catalog, JvmAudioDecoder())
            val taken = measureTime { SpeechClips.loadAll().forEach { rows.add(read(recognizer, id, it)) } }
            times.add("$id: all clips in ${taken.inWholeSeconds} s.")
        }

        write("baseline.md", summary(rows) + "" + times + "")
        write("clips.md", clips(rows))
    }

    private fun read(recognizer: OnDeviceSpeechRecognizer, model: String, clip: SpeechClip): Row {
        val detected = recognize(recognizer, clip, null)
        val given = clip.language
        val hinted = if (given == null || detected.language == given) detected else recognize(recognizer, clip, given)
        // For silence any text is an error, and the language does not count.
        val error = score.errorRate(given ?: Language.English, clip.expected.readText(Charsets.UTF_8), hinted.text)

        return Row(model, clip, error, detected.language, hinted.text)
    }

    private fun recognize(recognizer: OnDeviceSpeechRecognizer, clip: SpeechClip, hint: Language?): RecognitionResult {
        val outcome = runBlocking { recognizer.recognize(fileAudioInput(clip.audio), hint) }

        return assertIs<Outcome.Success<RecognitionResult>>(outcome, "${clip.name}: $outcome").value
    }

    private fun summary(rows: List<Row>): List<String> {
        val header =
            listOf(
                "## Speech: mean error in percent (words; characters for zh and ja), language given",
                "",
                MarkdownTable.row("model", "voice", "language", "clips", "error", "worst", "language detected"),
                MarkdownTable.row(*Array(7) { "---" }),
            )
        val groups =
            rows.filter { it.clip.language != null }
                .groupBy { Triple(it.model, it.clip.source, it.clip.language!!.code) }
                .map { (key, group) ->
                    MarkdownTable.row(
                        key.first,
                        MarkdownTable.cell(key.second),
                        key.third,
                        group.size.toString(),
                        MarkdownTable.number(group.sumOf { it.error } / group.size * 100),
                        MarkdownTable.number(group.maxOf { it.error } * 100),
                        "${group.count { it.detected == it.clip.language }}/${group.size}",
                    )
                }
        val silence =
            rows.filter { it.clip.language == null }
                .map { "${it.model}, ${it.clip.name}: ${if (it.text.isEmpty()) "no text" else "text where there is no speech"}." }

        return header + groups + "" + silence
    }

    private fun clips(rows: List<Row>): List<String> =
        listOf(
            MarkdownTable.row("model", "clip", "error", "detected", "read"),
            MarkdownTable.row(*Array(5) { "---" }),
        ) +
            rows.map {
                MarkdownTable.row(
                    it.model,
                    it.clip.name,
                    MarkdownTable.number(it.error * 100),
                    it.detected.code,
                    it.text.replace("\n", " ¶ ").replace('|', '/'),
                )
            }

    private fun write(name: String, lines: List<String>) {
        val report = File("build/reports/speech/$name")
        report.parentFile.mkdirs()
        report.writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        println(lines.joinToString("\n"))
    }
}
