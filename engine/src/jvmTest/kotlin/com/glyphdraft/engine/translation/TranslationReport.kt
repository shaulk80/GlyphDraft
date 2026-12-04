package com.glyphdraft.engine.translation

import com.glyphdraft.core.Language
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.cell
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.number
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.row

/**
 * One fixture translated: how much was read wrongly ([errorRate]), what that cost the translation ([chrf]) and the time it
 * took. [source] is who made the fixture (the kinds are reported apart).
 */
internal data class TranslationRow(
    val name: String,
    val language: Language,
    val source: Enum<*>,
    val to: Language,
    val errorRate: Double,
    val chrf: Double,
    val seconds: Double,
    val note: String = "",
)

/** The column titles that differ between the fixture sets. */
internal class TranslationColumns(val source: String, val item: String, val items: String, val error: String)

/** The Markdown tables of a fixture set that was translated: the means per language and kind of fixture, then each one. */
internal object TranslationReport {
    private val handwriting = TranslationColumns("Samples", "Page", "Pages", "CER %")
    private val speech = TranslationColumns("Voice", "Clip", "Clips", "Error %")

    fun handwriting(rows: List<TranslationRow>, notRun: List<String>): String {
        val intro =
            "chrF (0 to 100) of the translation of the lines that were read against the translation of the lines of the page's " +
                "exact text, by the same models; CER of the reading as in the baseline. Seconds: reading the page and " +
                "translating it as the app does. Reported only, never a gate."
        val lines = listOf("## Handwriting to translation (on-device)", "", intro, "") + tables(handwriting, rows)

        return document(lines, notRun)
    }

    /** [rowsByModel] holds the clips per speech model; [notes] says which model was left out. */
    fun speech(rowsByModel: Map<String, List<TranslationRow>>, notRun: List<String>, notes: List<String>): String {
        val intro =
            "chrF (0 to 100) of the translation of what was heard against the translation of the clip's exact text, by the " +
                "same models; error of the reading as in the speech baseline (words; characters for zh and ja). The exact " +
                "texts spell numbers out and the speech models write many as digits, which lowers the chrF without a " +
                "mistake. Seconds: recognizing the clip and translating it. Reported only, never a gate."
        val sections = rowsByModel.flatMap { (model, rows) -> listOf("", "### $model", "") + tables(speech, rows) }
        val left = notes.flatMap { listOf("", it) }

        return document(listOf("## Speech to translation (on-device)", "", intro) + sections + left, notRun)
    }

    private fun document(lines: List<String>, notRun: List<String>): String {
        val left =
            if (notRun.isEmpty()) {
                emptyList()
            } else {
                listOf("", "Not run, a model of the direction is not installed: ${notRun.joinToString()}.")
            }

        return (lines + left).joinToString("\n", postfix = "\n")
    }

    private fun tables(columns: TranslationColumns, rows: List<TranslationRow>): List<String> =
        languageTable(columns, rows) + "" + itemTable(columns, rows)

    private fun languageTable(columns: TranslationColumns, rows: List<TranslationRow>): List<String> {
        val groups = rows.groupBy { Triple(it.language, it.source, it.to) }
        val header =
            listOf(
                row("Language", columns.source, "Into", columns.items, "Mean ${columns.error}", "Mean chrF"),
                "|---|---|---|---|---|---|",
            )

        return header +
            groups.map { (key, group) ->
                val (language, source, to) = key
                row(
                    language.displayName,
                    cell(source),
                    to.displayName,
                    group.size.toString(),
                    number(group.map { it.errorRate }.average() * 100),
                    number(group.map { it.chrf }.average()),
                )
            }
    }

    private fun itemTable(columns: TranslationColumns, rows: List<TranslationRow>): List<String> =
        listOf(row(columns.item, columns.error, "chrF", "Seconds", "Note"), "|---|---|---|---|---|") +
            rows.map { row(it.name, number(it.errorRate * 100), number(it.chrf), number(it.seconds), it.note) }
}
