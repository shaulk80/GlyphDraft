package spike

import com.glyphdraft.core.Outcome
import java.io.File
import java.io.IOException

/**
 * A mistake the writer made on a page: the words as written and as meant. [visible] says whether it can be noticed from
 * the page itself (spelling, grammar or sense); if not, no reader can know what was meant, and a correction should
 * leave the words.
 */
class Mistake(val page: String, val written: String, val meant: String, val visible: Boolean) {
    fun isIn(text: String): Boolean = holds(text, written)

    fun isMendedIn(text: String): Boolean = holds(text, meant)

    private fun holds(text: String, words: String): Boolean = oneLine(text).contains(oneLine(words))

    private fun oneLine(text: String): String = text.lowercase().replace(Regex("\\s+"), " ")
}

object Mistakes {
    fun load(file: File): Outcome<List<Mistake>> =
        try {
            val rows = file.readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }.map { it.split('\t') }
            val bad = rows.firstOrNull { it.size != 4 }
            if (bad != null) {
                Outcome.Failure("${file.path} has a row without four columns: $bad")
            } else {
                Outcome.Success(rows.map { (page, written, meant, visible) -> Mistake(page, written, meant, visible == "yes") })
            }
        } catch (e: IOException) {
            Outcome.Failure("${file.path} could not be read: ${e.message}", e)
        }
}
