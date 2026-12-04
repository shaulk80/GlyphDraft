package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.ModelFile
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable
import com.glyphdraft.engine.translation.TextSegmenter
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.measureTime
import kotlinx.coroutines.runBlocking

/**
 * The speech fixtures read by [OnDeviceSpeechRecognizer] with the real models: reported, never judged. It fails only
 * when a clip cannot be read at all. The tables go to `build/reports/speech/` (`baseline.md`, and `clips.md` with what
 * was read in each clip). For Chinese and Japanese the table also has the longest sentence, which tells whether the
 * reading has its punctuation on the machine at hand (decision 0040). Base is downloaded when downloads are allowed; small is measured only where it already is.
 *
 * A clip is read with the language to be detected; when another one is detected, it is read again with the language
 * given, which is what the error figure is of.
 */
class SpeechBaselineTest {
    private class Row(val model: String, val clip: SpeechClip, val error: Double, val detected: Language, val text: String)

    private val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))
    private val segmenter = TextSegmenter()

    @Test
    fun thePromptsAreWhatTheySay() {
        val catalog = TestModels.catalogWith("SpeechBaselineTest", setOf(SpeechManifest.BASE)) ?: return
        val files = SpeechManifest.filesOf(SpeechManifest.BASE)!!
        fun text(file: ModelFile) = catalog.pathOf(file).toFile().readText(Charsets.UTF_8)

        val vocabulary =
            WhisperVocabularyReader.read(text(files.vocabulary), text(files.addedTokens), text(files.generationConfig))

        val read = assertIs<Outcome.Success<WhisperVocabulary>>(vocabulary).value
        val prompts =
            listOf(
                LanguagePrompts.SIMPLIFIED_CHINESE to "以下是简体中文的句子。",
                LanguagePrompts.PUNCTUATED_CHINESE to "好的。那么，我们开始吧。首先，有一个通知。",
                LanguagePrompts.PUNCTUATED_JAPANESE to "そうですね。では、始めましょう。まず、お知らせがあります。",
            )
        for ((ids, sentence) in prompts) {
            assertEquals(sentence, read.text(ids.toList()))
        }
    }

    @Test
    fun reportTheErrorOfEveryClip() {
        if (TestModels.catalogWith("SpeechBaselineTest", setOf(SpeechManifest.BASE)) == null) {
            return
        }

        val rows = ArrayList<Row>()
        val times = ArrayList<String>()
        for (id in listOf(SpeechManifest.BASE, SpeechManifest.SMALL)) {
            val recognizer = installedRecognizer(id)
            if (recognizer == null) {
                times.add("$id: not installed, not measured.")
                continue
            }

            val taken = measureTime { SpeechClips.loadAll().forEach { rows.add(read(recognizer, id, it)) } }
            times.add("$id: all clips in ${taken.inWholeSeconds} s.")
        }

        write("baseline.md", summary(rows) + "" + times + "")
        write("clips.md", clips(rows))
    }

    private fun read(recognizer: OnDeviceSpeechRecognizer, model: String, clip: SpeechClip): Row {
        val outcome = runBlocking { recognizer.readClip(clip) }
        val reading = assertIs<Outcome.Success<ClipReading>>(outcome, "${clip.name}: $outcome").value
        val text = reading.asGiven.text
        // For silence any text is an error, and the language does not count.
        val error = score.errorRate(clip.language ?: Language.English, clip.expected.readText(Charsets.UTF_8), text)

        return Row(model, clip, error, reading.detected, text)
    }

    private fun summary(rows: List<Row>): List<String> {
        val header =
            listOf(
                "## Speech: mean error in percent (words; characters for zh and ja), language given",
                "",
                "Longest sentence: in characters, as the translator cuts what was read (zh, ja). A long one has lost its " +
                    "punctuation, and its translation may lose parts (#96).",
                "",
                MarkdownTable.row("model", "voice", "language", "clips", "error", "worst", "language detected", "longest sentence"),
                MarkdownTable.row(*Array(8) { "---" }),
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
                        longestSentence(group),
                    )
                }
        val silence =
            rows.filter { it.clip.language == null }
                .map { "${it.model}, ${it.clip.name}: ${if (it.text.isEmpty()) "no text" else "text where there is no speech"}." }

        return header + groups + "" + silence
    }

    /** Only for the languages whose sentence marks the models are asked for; "-" for the others. */
    private fun longestSentence(group: List<Row>): String {
        val language = group.first().clip.language
        if (language != Language.Chinese && language != Language.Japanese) {
            return "-"
        }

        return group.flatMap { segmenter.segment(it.text).sentences }.maxOfOrNull { it.length }?.toString() ?: "0"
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
