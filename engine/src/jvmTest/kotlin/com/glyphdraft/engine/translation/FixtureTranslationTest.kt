package com.glyphdraft.engine.translation

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.packsForRoute
import com.glyphdraft.engine.ocr.TestModels
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Translates the 30 reference sentences (`src/test/resources/translation`) with the real OPUS-MT models through the whole
 * translator (segmenter, tokenizer, route, decode loop) and compares them with the hand translations by chrF.
 *
 * Every direction that is installed is measured and its figure printed next to the one of the spike; a figure more than
 * [WARNING_MARGIN] under it prints a WARNING (nothing fails). A figure under its floor (the spike figure minus
 * [FLOOR_MARGIN]) fails the test: that is a regression of the decode loop or the tokenizer, not a matter of taste.
 * The same sentences written in capitals are judged the same way against the figures of decision 0028.
 *
 * On CI only [REQUIRED] is downloaded (about 350 MB in the cache); with more directions in the models folder (see
 * [TestModels]) they are measured as well, which is how the Hebrew and the other directions were checked.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*FixtureTranslationTest*"`
 */
class FixtureTranslationTest {
    /** Directions and pairs with the chrF of the spike (docs/spikes/m3-translation.md); a pair of two languages goes through English (or Russian). */
    private val cases =
        listOf(
            Case(Language.English, Language.German, 81.5, inCapitals = 81.7),
            Case(Language.German, Language.English, 85.9, inCapitals = 80.6),
            Case(Language.English, Language.French, 82.4, inCapitals = 82.2),
            Case(Language.French, Language.English, 79.0, inCapitals = 78.7),
            Case(Language.English, Language.Spanish, 83.4, inCapitals = 84.1),
            Case(Language.Spanish, Language.English, 81.9, inCapitals = 81.9),
            Case(Language.English, Language.Russian, 70.3, inCapitals = 70.9),
            Case(Language.Russian, Language.English, 72.6, inCapitals = 72.6),
            Case(Language.English, Language.Chinese, 37.1, inCapitals = 35.1),
            Case(Language.Chinese, Language.English, 72.9),
            Case(Language.Japanese, Language.English, 72.3),
            // The spike said 82.5 for this one: its tokenizer ended sentences with id 0 instead of the end id 25568 of this model.
            Case(Language.Hebrew, Language.English, 78.9),
            Case(Language.Russian, Language.Hebrew, 68.2, inCapitals = 67.7),
            Case(Language.German, Language.French, 78.4),
            Case(Language.Russian, Language.German, 74.6),
            Case(Language.Japanese, Language.German, 67.7),
            Case(Language.English, Language.Hebrew, 67.3),
            // Hebrew pairs through the hubs (task 6, decision 0016): measured with the shipped routes, not in the spike.
            Case(Language.Hebrew, Language.German, 75.6),
            Case(Language.Hebrew, Language.Russian, 64.6),
            Case(Language.German, Language.Hebrew, 66.0),
        )

    @Test
    fun everyInstalledDirectionScoresAsInTheSpike() {
        judge(cases.map { Run(it, it.label, it.spike) { text -> text } })
    }

    @Test
    fun textInCapitalsIsTranslatedAlmostAsWell() {
        judge(
            cases.mapNotNull { case ->
                case.inCapitals?.let { expected -> Run(case, "${case.label} capitals", expected) { text -> text.uppercase() } }
            },
        )
    }

    private fun judge(runs: List<Run>) {
        val catalog = TestModels.catalogWith("FixtureTranslationTest", REQUIRED)
        if (catalog == null) {
            return
        }

        val translator = OnDeviceTranslator(catalog, OnnxDirectionSource(catalog))
        val failures = ArrayList<String>()
        translator.use {
            for (run in runs) {
                val needed = catalog.packsForRoute(run.case.from, run.case.to).orEmpty().map { it.id }
                val missing = needed.filter { it !in catalog.installedPackIds.value }
                if (missing.isNotEmpty()) {
                    println("${run.label} not measured: $missing not installed.")
                    continue
                }

                failures.addAll(measure(run, translator))
            }
        }

        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    private fun measure(run: Run, translator: OnDeviceTranslator): List<String> {
        val case = run.case
        val sources = lines(case.from.code).map(run.written)
        val references = lines(case.to.code)
        val outcome = runBlocking { translator.translate(sources.joinToString(PARAGRAPH), case.from, case.to) }
        if (outcome is Outcome.Failure) {
            return listOf("${run.label}: ${outcome.message}")
        }

        val translation = (outcome as Outcome.Success).value
        val hypotheses = translation.text.split(PARAGRAPH)
        if (hypotheses.size != references.size) {
            return listOf("${run.label}: ${hypotheses.size} translated paragraphs for ${references.size} sentences")
        }

        writeOutput(run.label, sources, hypotheses, references)
        val score = Chrf.score(hypotheses, references)
        val note = if (score < run.expected - WARNING_MARGIN) "  WARNING: more than $WARNING_MARGIN under the expected figure" else ""
        println("${run.label} chrF %.1f (expected %.1f, route %s)%s".format(score, run.expected, translation.route.joinToString(">") { it.code }, note))
        if (note.isNotEmpty()) {
            for (index in hypotheses.indices) {
                println("  [${index + 1}] ${sources[index]}")
                println("      got: ${hypotheses[index]}")
                println("      ref: ${references[index]}")
            }
        }

        if (score < run.expected - FLOOR_MARGIN) {
            return listOf("${run.label}: chrF %.1f is under the floor of %.1f".format(score, run.expected - FLOOR_MARGIN))
        }

        return emptyList()
    }

    /** The sentences of one run as source, output and reference, in `build/translation-output/<from>-<to>.txt`, for a human read. */
    private fun writeOutput(label: String, sources: List<String>, hypotheses: List<String>, references: List<String>) {
        val text =
            sources.indices.joinToString("\n\n") { index ->
                "[${index + 1}] ${sources[index]}\nOutput:    ${hypotheses[index]}\nReference: ${references[index]}"
            }
        val file = File(OUTPUT_DIRECTORY, "${label.replace(" to ", "-").replace(' ', '-')}.txt")
        file.parentFile.mkdirs()
        file.writeText(text + "\n", Charsets.UTF_8)
    }

    private fun lines(code: String): List<String> =
        File(DIRECTORY, "$code.txt").readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }

    /** [inCapitals] is null for a source language without capitals, or one that was not measured. */
    private class Case(val from: Language, val to: Language, val spike: Double, val inCapitals: Double? = null) {
        val label: String get() = "${from.code} to ${to.code}"
    }

    /** One measurement of [case]: the source sentences as [written] changes them, judged against [expected]. */
    private class Run(val case: Case, val label: String, val expected: Double, val written: (String) -> String)

    private companion object {
        val DIRECTORY = File("src/test/resources/translation")
        val OUTPUT_DIRECTORY = File("build/translation-output")
        const val PARAGRAPH = "\n\n"
        const val WARNING_MARGIN = 2.0
        const val FLOOR_MARGIN = 5.0

        /** What CI downloads: both ways of German and English, and French, so that German to French goes through English. */
        val REQUIRED = setOf("mt-en-de", "mt-de-en", "mt-en-fr")
    }
}
