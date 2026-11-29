package spike

import com.glyphdraft.core.Language
import com.glyphdraft.engine.ocr.Cer
import com.glyphdraft.engine.ocr.handwriting.HandwritingScore
import com.glyphdraft.engine.ocr.handwriting.LetterCase
import java.io.File

/**
 * One fixture page: its image, language, the group its figure is reported in, the text on it and how a reading of it is
 * scored.
 */
class Page(
    val name: String,
    val language: Language,
    val group: String,
    val image: File,
    val expected: String,
    val errorRate: (String) -> Double,
)

/**
 * The two fixture sets of the engine, read from the repository root (the working directory of every run), or any folder
 * laid out like the printed set (`manifest.tsv`, `<name>.png`, `<name>.txt`).
 */
object Pages {
    private val fixtures = File("engine/src/test/resources/fixtures")

    fun load(set: String): List<Page> =
        when (set) {
            "handwriting" -> handwriting()
            "printed" -> printed(fixtures)
            else -> printed(File(set))
        }

    private fun handwriting(): List<Page> {
        val folder = File(fixtures, "handwriting")

        return rows(File(folder, "manifest.tsv")).mapNotNull { cells ->
            val (name, code, source) = cells
            val letterCase = LetterCase.valueOf(cells.last().uppercase())
            val expected = File(folder, "$name.txt").readText(Charsets.UTF_8)
            pageOf(name, code, source, File(folder, "$name.jpg"), expected) { HandwritingScore.errorRate(expected, it, letterCase) }
        }
    }

    /** The mixed page is left out: it has no single language. */
    private fun printed(folder: File): List<Page> =
        rows(File(folder, "manifest.tsv")).mapNotNull { cells ->
            val (name, code) = cells
            val expected = File(folder, "$name.txt").readText(Charsets.UTF_8)
            pageOf(name, code, "printed", File(folder, "$name.png"), expected) { Cer.of(expected, it) }
        }

    private fun pageOf(
        name: String,
        code: String,
        group: String,
        image: File,
        expected: String,
        errorRate: (String) -> Double,
    ): Page? {
        val language = Language.Supported.firstOrNull { it.code == code } ?: return null

        return Page(name, language, group, image, expected, errorRate)
    }

    private fun rows(manifest: File): List<List<String>> {
        if (!manifest.isFile) {
            System.err.println("There is no ${manifest.path}.")
            return emptyList()
        }

        return manifest.readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }.map { it.split('\t') }
    }
}
