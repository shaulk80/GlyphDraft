package com.glyphdraft.engine.ocr.photos

import com.glyphdraft.core.Language
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.LetterCase
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What was photographed: a printed page or a handwritten one. */
internal enum class Kind { PRINT, HANDWRITING }

/** How the photo was taken. [PLAIN] is a steady shot in good light; the others change one thing. */
internal enum class Condition { PLAIN, DIM, DARK, TILTED, GLARE }

/**
 * One row of the photo manifest: the photo `<name>.jpg` of a page whose text and scan already are fixtures. [source] is
 * the fixture name below `fixtures` (`en-clean`, `handwriting/en-03`): its `.txt` is the expected text and its image
 * the scan the photo is compared with.
 */
internal data class PhotoCase(
    val name: String,
    val source: String,
    val language: Language,
    val kind: Kind,
    val condition: Condition,
    val letterCase: LetterCase,
) {
    val photo: File get() = File(PhotoPages.folder, "$name.jpg")
    val expected: File get() = File(TestModels.fixtures, "$source.txt")

    /** The image of the same text that is not a photo: a PNG (print) or a JPEG (handwriting); the PNG path when neither exists. */
    val scan: File
        get() {
            val candidates = listOf("png", "jpg").map { File(TestModels.fixtures, "$source.$it") }
            return candidates.firstOrNull { it.isFile } ?: candidates.first()
        }
}

/** The photo fixtures (`src/test/resources/fixtures/photos`, see the README there). */
internal object PhotoPages {
    const val MANIFEST = "manifest.tsv"
    private const val COLUMNS = 6

    val folder = File(TestModels.fixtures, "photos")

    fun load(): List<PhotoCase> =
        File(folder, MANIFEST)
            .readLines(Charsets.UTF_8)
            .drop(1)
            .filter { it.isNotBlank() }
            .map { case(it) }

    private fun case(row: String): PhotoCase {
        val cells = row.split('\t')
        assertEquals(COLUMNS, cells.size, "$MANIFEST row: $row")
        val (name, source, code) = cells
        val language = assertNotNull(Language.Supported.firstOrNull { it.code == code }, "$MANIFEST, $name: unknown language $code")

        return PhotoCase(
            name = name,
            source = source,
            language = language,
            kind = valueOf<Kind>(cells[3], name),
            condition = valueOf<Condition>(cells[4], name),
            letterCase = valueOf<LetterCase>(cells[5], name),
        )
    }

    private inline fun <reified T : Enum<T>> valueOf(cell: String, name: String): T =
        assertNotNull(enumValues<T>().firstOrNull { it.name.lowercase() == cell }, "$MANIFEST, $name: unknown value $cell")
}
