package spike

import java.util.Locale

/** Markdown tables of the cloud runs: accuracy, what was invented, time and cost, and the correction. */
class CloudReport(private val readings: List<CloudReading>, private val mistakes: List<Mistake>) {
    private val runs = readings.groupBy { it.run }
    private val spaced = listOf("en", "ru", "he", "de", "fr", "es")

    /** Mean CER per run and group; a figure from fewer pages than the others of its column says from how many. */
    fun errorRates(): String {
        val columns = readings.map { Report.column(it.page) }.distinct()
        val full = columns.associateWith { column -> runs.values.maxOf { of(it, column).size } }
        val rows =
            runs.map { (run, pages) ->
                listOf(run) +
                    columns.map { column ->
                        val inColumn = of(pages, column)
                        if (inColumn.isEmpty()) {
                            ""
                        } else {
                            val short = if (inColumn.size < full.getValue(column)) " (${inColumn.size} p.)" else ""
                            Report.percent(inColumn.map { it.errorRate }.average()) + short
                        }
                    }
            }

        return Report.table(listOf("Run") + columns, rows)
    }

    /** The share of the words in the readings that are not on the page: misread and invented words alike. */
    fun strangeWords(): String {
        val columns = readings.filter { it.page.language.code in spaced }.map { Report.column(it.page) }.distinct()
        val rows =
            runs.map { (run, pages) ->
                listOf(run) +
                    columns.map { column ->
                        val inColumn = of(pages, column)
                        val words = inColumn.map { Words.of(it.page.expected) to Words.of(it.written) }
                        val read = words.sumOf { it.second.size }
                        if (read == 0) "" else Report.percent(words.sumOf { Words.notIn(it.first, it.second) }.toDouble() / read)
                    }
            }

        return Report.table(listOf("Run") + columns, rows)
    }

    fun cost(): String {
        val header = listOf("Run", "Pages", "Worst page, CER %", "Median s", "Longest s", "Thinking tokens per page", "USD per 100 pages")
        val rows =
            runs.map { (run, pages) ->
                val worst = pages.maxBy { it.errorRate }
                val seconds = pages.map { it.seconds }.sorted()
                listOf(
                    run,
                    pages.size.toString(),
                    "${Report.percent(worst.errorRate)} (${worst.page.name})",
                    number("%.1f", median(seconds)),
                    number("%.1f", seconds.last()),
                    number("%.0f", pages.map { it.thinkingTokens }.average()),
                    number("%.3f", pages.map { it.usd }.average() * 100),
                )
            }

        return Report.table(header, rows)
    }

    /**
     * What happened to the writer's known mistakes: whether the text as written kept them and, for the runs that asked
     * for a corrected text too, which of them it mended and how much it changed in all.
     */
    fun writersMistakes(): String {
        val header =
            listOf("Run", "Kept as written", "Pages with both", "Visible ones mended", "Hidden ones changed", "Changed word runs")
        val rows =
            runs.map { (run, pages) ->
                val kept = share(known(pages)) { mistake, page -> mistake.isIn(page.written) }
                val both = pages.filter { it.corrected != null }
                val correction =
                    if (both.isEmpty()) listOf("", "", "", "") else correction(both)
                listOf(run, kept) + correction
            }

        return Report.table(header, rows)
    }

    /** Every change between the two texts of a reading, one per line. */
    fun changes(): String =
        readings.filter { it.corrected != null }.joinToString("") { reading ->
            Words.changes(reading.written, reading.corrected.orEmpty())
                .joinToString("") { "${reading.run}\t${reading.page.name}\t$it\n" }
        }

    /** One line per reading, tab separated, for a closer look. */
    fun details(): String =
        readings.joinToString("") {
            listOf(it.run, it.page.name, Report.percent(it.errorRate), it.seconds, it.usd, it.finish, it.servedModel)
                .joinToString("\t", postfix = "\n")
        }

    private fun correction(both: List<CloudReading>): List<String> {
        val (visible, hidden) = known(both).partition { it.first.visible }
        // Only a mistake that the text as written kept can be changed by the correction.
        val hiddenKept = hidden.filter { it.first.isIn(it.second.written) }

        return listOf(
            both.size.toString(),
            share(visible) { mistake, page -> mistake.isMendedIn(page.corrected.orEmpty()) },
            share(hiddenKept) { mistake, page -> !mistake.isIn(page.corrected.orEmpty()) },
            both.sumOf { Words.changes(it.written, it.corrected.orEmpty()).size }.toString(),
        )
    }

    private fun known(pages: List<CloudReading>): List<Pair<Mistake, CloudReading>> =
        pages.flatMap { page -> mistakes.filter { it.page == page.page.name }.map { it to page } }

    private fun of(pages: List<CloudReading>, column: String) = pages.filter { Report.column(it.page) == column }

    private fun share(known: List<Pair<Mistake, CloudReading>>, counts: (Mistake, CloudReading) -> Boolean): String =
        "${known.count { counts(it.first, it.second) }} of ${known.size}"

    private fun median(sorted: List<Double>): Double = (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2

    private fun number(format: String, value: Double): String = String.format(Locale.ROOT, format, value)
}
