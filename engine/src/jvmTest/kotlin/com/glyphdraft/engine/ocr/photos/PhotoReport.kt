package com.glyphdraft.engine.ocr.photos

import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.cell
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.number
import com.glyphdraft.engine.ocr.handwriting.MarkdownTable.row

/** What the models made of one photo, and of the scan of the same text. [note] is the engine's doubt or "no text". */
internal data class PhotoScore(val case: PhotoCase, val photoRate: Double, val scanRate: Double, val note: String = "") {
    val difference: Double get() = photoRate - scanRate
}

/** The Markdown tables of the photo baseline: the mean per kind and condition, then every photo beside its scan. */
internal object PhotoReport {
    fun markdown(scores: List<PhotoScore>): String {
        val lines = ArrayList<String>()
        lines.add("## Photo baseline (shipped models)")
        lines.add("")
        if (scores.isEmpty()) {
            lines.add("No photos in the manifest yet.")
            return lines.joinToString("\n", postfix = "\n")
        }

        lines.add(
            "Character error rate (CER) of a phone photo and of the scan of the same text (for a handwritten page, the fixture photo " +
                "of it), each read in its own language, counted like the handwriting baseline. Difference is photo minus scan: " +
                "what the camera costs. " +
                "Reported only, never a gate.",
        )
        lines.add("")
        lines.addAll(conditionTable(scores))
        lines.add("")
        lines.addAll(photoTable(scores))

        return lines.joinToString("\n", postfix = "\n")
    }

    private fun conditionTable(scores: List<PhotoScore>): List<String> {
        val rows = scores.groupBy { it.case.kind to it.case.condition }
        val order = rows.keys.sortedWith(compareBy({ it.first }, { it.second }))

        return listOf("| Kind | Condition | Photos | Photo CER % | Scan CER % | Difference |", "|---|---|---|---|---|---|") +
            order.map { key ->
                val photos = rows.getValue(key)
                row(
                    cell(key.first),
                    cell(key.second),
                    photos.size.toString(),
                    percent(photos.map { it.photoRate }.average()),
                    percent(photos.map { it.scanRate }.average()),
                    percent(photos.map { it.difference }.average()),
                )
            }
    }

    private fun photoTable(scores: List<PhotoScore>): List<String> =
        listOf("| Photo | Language | Condition | Photo CER % | Scan CER % | Difference | Note |", "|---|---|---|---|---|---|---|") +
            scores.map {
                row(
                    it.case.name,
                    it.case.language.code,
                    cell(it.case.condition),
                    percent(it.photoRate),
                    percent(it.scanRate),
                    percent(it.difference),
                    it.note,
                )
            }

    private fun percent(rate: Double): String = number(rate * 100)
}
