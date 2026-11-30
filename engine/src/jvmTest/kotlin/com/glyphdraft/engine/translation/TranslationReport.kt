package com.glyphdraft.engine.translation

import com.glyphdraft.core.Language
import com.glyphdraft.engine.ocr.handwriting.HandwritingPage
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.cell
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.number
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.row

/** One page translated: how much was misread ([errorRate]), what that cost the translation ([chrf]) and the time it took. */
internal data class PageTranslation(
    val page: HandwritingPage,
    val to: Language,
    val errorRate: Double,
    val chrf: Double,
    val seconds: Double,
    val note: String = "",
)

/** The Markdown tables of handwriting to translation: the means per language and kind of sample, then every page. */
internal object TranslationReport {
    fun markdown(translations: List<PageTranslation>, notRun: List<String>): String {
        val lines = ArrayList<String>()
        lines.add("## Handwriting to translation (on-device)")
        lines.add("")
        lines.add(
            "chrF (0 to 100) of the translation of the lines that were read against the translation of the lines of the page's " +
                "exact text, by the same models; CER of the reading as in the baseline. Seconds: reading the page and " +
                "translating it as the app does. Reported only, never a gate.",
        )
        lines.add("")
        lines.addAll(languageTable(translations))
        lines.add("")
        lines.addAll(pageTable(translations))
        if (notRun.isNotEmpty()) {
            lines.add("")
            lines.add("Not run, a model of the direction is not installed: ${notRun.joinToString()}.")
        }

        return lines.joinToString("\n", postfix = "\n")
    }

    private fun languageTable(translations: List<PageTranslation>): List<String> {
        val rows = translations.groupBy { Triple(it.page.language, it.page.source, it.to) }

        return listOf("| Language | Samples | Into | Pages | Mean CER % | Mean chrF |", "|---|---|---|---|---|---|") +
            rows.map { (key, pages) ->
                val (language, source, to) = key
                row(
                    language.displayName,
                    cell(source),
                    to.displayName,
                    pages.size.toString(),
                    number(pages.map { it.errorRate }.average() * 100),
                    number(pages.map { it.chrf }.average()),
                )
            }
    }

    private fun pageTable(translations: List<PageTranslation>): List<String> =
        listOf("| Page | CER % | chrF | Seconds | Note |", "|---|---|---|---|---|") +
            translations.map {
                row(it.page.name, number(it.errorRate * 100), number(it.chrf), number(it.seconds), it.note)
            }
}
