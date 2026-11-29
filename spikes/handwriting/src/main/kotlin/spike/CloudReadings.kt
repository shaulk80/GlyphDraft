package spike

import com.glyphdraft.core.Outcome
import java.io.File
import java.io.IOException

/** What one cloud run answered for one page, as `cloud/read.py` saved it. */
class CloudReading(
    val run: String,
    val page: Page,
    val written: String,
    /** The corrected text of a run that asked for both; null if it did not, or if the answer had none. */
    val corrected: String?,
    private val figures: Map<String, String>,
) {
    val errorRate: Double = page.errorRate(written)
    val seconds: Double = number("seconds")
    val thinkingTokens: Double = number("thinking_tokens")
    val usd: Double = number("usd")
    val finish: String = figures["finish"].orEmpty()
    val servedModel: String = figures["served_model"].orEmpty()

    private fun number(name: String): Double = figures[name]?.toDoubleOrNull() ?: Double.NaN
}

/** A folder with one folder per run, each holding `<page>.txt`, `<page>.meta.tsv` and maybe `<page>.corrected.txt`. */
object CloudReadings {
    fun load(folder: File, pages: List<Page>): Outcome<List<CloudReading>> {
        val runs = folder.listFiles { file -> file.isDirectory }?.sortedBy { it.name }
        if (runs.isNullOrEmpty()) {
            return Outcome.Failure("There is no run in ${folder.path}.")
        }

        return try {
            Outcome.Success(runs.flatMap { run -> pages.mapNotNull { reading(run, it) } })
        } catch (e: IOException) {
            Outcome.Failure("A reading in ${folder.path} could not be read: ${e.message}", e)
        }
    }

    private fun reading(run: File, page: Page): CloudReading? {
        val written = File(run, "${page.name}.txt")
        if (!written.isFile) {
            return null
        }

        val corrected = File(run, "${page.name}.corrected.txt")
        val figures =
            File(run, "${page.name}.meta.tsv")
                .readLines(Charsets.UTF_8)
                .associate { it.substringBefore('\t') to it.substringAfter('\t') }

        return CloudReading(
            run = run.name,
            page = page,
            written = written.readText(Charsets.UTF_8),
            corrected = if (corrected.isFile) corrected.readText(Charsets.UTF_8) else null,
            figures = figures,
        )
    }
}
