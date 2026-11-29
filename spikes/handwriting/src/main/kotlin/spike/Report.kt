package spike

import java.util.Locale

/** Markdown tables of a run: one row per configuration, one column per language and kind of sample. */
object Report {
    fun summary(results: List<PageResult>): String {
        val columns = results.map { column(it.page) }.distinct()
        val rows = results.groupBy { it.config }
        val header = listOf("Configuration") + columns + listOf("Detect ms", "Read ms", "Boxes")

        val lines =
            rows.map { (config, pages) ->
                val rates = columns.map { name ->
                    val inColumn = pages.filter { column(it.page) == name }
                    if (inColumn.isEmpty()) "" else percent(inColumn.map { it.errorRate }.average())
                }
                val detect = pages.map { it.detectMillis }.average()
                val read = pages.map { it.readMillis }.average()
                val boxes = pages.map { it.boxes }.average()
                listOf(config.name) + rates + listOf(whole(detect), whole(read), whole(boxes))
            }

        return table(header, lines)
    }

    /** One line per page and configuration, tab separated, for a closer look. */
    fun details(results: List<PageResult>): String =
        results.joinToString("\n", postfix = "\n") {
            listOf(it.config.name, it.page.name, percent(it.errorRate), it.boxes, it.detectMillis, it.readMillis, it.text.replace("\n", "\\n"))
                .joinToString("\t")
        }

    /** A Markdown table. */
    fun table(header: List<String>, rows: List<List<String>>): String =
        (listOf(header, header.map { "---" }) + rows).joinToString("\n", transform = ::row)

    fun column(page: Page): String = "${page.language.code} ${page.group}"

    fun percent(rate: Double): String = String.format(Locale.ROOT, "%.1f", rate * 100)

    private fun row(cells: List<String>): String = cells.joinToString(" | ", prefix = "| ", postfix = " |")

    private fun whole(value: Double): String = String.format(Locale.ROOT, "%.0f", value)
}
