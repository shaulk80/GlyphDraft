package com.glyphdraft.engine.models

import com.glyphdraft.core.Outcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RetiredModelFilesTest {
    private val models = Files.createTempDirectory("glyphdraft-retired")

    private fun write(path: String): Path {
        val file = models.resolve(path)
        Files.createDirectories(file.parent)
        return Files.write(file, byteArrayOf(1))
    }

    @Test
    fun theNamedFilesAndTheirEmptyFoldersAreRemovedAndNothingElse() {
        val retired = listOf("old/det/model.onnx", "old/det/model.yml", "old/rec/model.onnx", "old/gone/model.onnx")
        retired.take(3).forEach(::write)
        // A file of the same folder that is not on the list, and a model of a pack that stays.
        val unlisted = write("old/rec/notes.txt")
        val kept = write("old/kept/model.onnx")

        val outcome = RetiredModelFiles(models, retired).remove()

        assertEquals(Outcome.Success(retired.take(3)), outcome)
        assertFalse(Files.exists(models.resolve("old/det")))
        assertTrue(Files.exists(unlisted))
        assertTrue(Files.exists(kept))
    }

    @Test
    fun nothingToRemoveIsNoProblem() {
        for (folder in listOf(models, models.resolve("never-made"))) {
            assertEquals(Outcome.Success(emptyList()), RetiredModelFiles(folder, ModelManifest.retiredPaths).remove(), "$folder")
        }
    }

    @Test
    fun aFileThatCannotBeDeletedIsAFailureAndTheOthersStillGo() {
        // A folder with content under the name of a file cannot be deleted, on every OS.
        write("old/stuck/model.onnx/inside")
        val other = write("old/det/model.onnx")

        val outcome = RetiredModelFiles(models, listOf("old/stuck/model.onnx", "old/det/model.onnx")).remove()

        assertIs<Outcome.Failure>(outcome)
        assertTrue("model.onnx" in outcome.message, outcome.message)
        assertFalse(Files.exists(other))
    }

    /** The state an update finds: which packs it says need a download, and which old files may go. */
    @Test
    fun anEarlierInstallIsOfferedAgainAndItsTellingFilesStayUntilThen() {
        val retired = ModelManifest.retiredPaths
        val latin = "ppocrv5/latin/inference.onnx"
        val cjk = "ppocrv5/cjk/inference.onnx"
        val eslav = ModelManifest.eslavModel.path

        class Case(val name: String, val onDisk: List<String>, val outdated: Set<String>, val kept: List<String>)

        val cases =
            listOf(
                Case("fresh install", emptyList(), emptySet(), emptyList()),
                Case("Latin before", listOf(latin, "ppocrv5/det/inference.onnx"), setOf(ModelManifest.LATIN_CJK), listOf(latin, cjk)),
                Case("Chinese before", listOf(cjk), setOf(ModelManifest.LATIN_CJK), listOf(latin, cjk)),
                Case("Russian before", listOf(eslav, "ppocrv5/det/inference.onnx"), setOf(ModelManifest.ESLAV), emptyList()),
                Case("Hebrew before", listOf(ModelManifest.hebrewData.path), setOf(ModelManifest.HEBREW), emptyList()),
            )

        for (case in cases) {
            val folder = Files.createTempDirectory("glyphdraft-update")
            for (path in case.onDisk) {
                Files.createDirectories(folder.resolve(path).parent)
                Files.write(folder.resolve(path), byteArrayOf(1))
            }

            val catalog = FileModelCatalog(ModelManifest.packs, folder)

            assertEquals(case.outdated, catalog.outdatedPackIds, case.name)
            assertEquals(retired - case.kept.toSet(), catalog.removable(retired), case.name)
        }
    }

    /** A path that is still in the manifest must never be deleted at start. */
    @Test
    fun noRetiredPathIsAFileOfAPack() {
        val used =
            (ModelManifest.packs + SpeechManifest.packs + TranslationManifest.packs).flatMap { it.files }.map { it.path }.toSet()

        assertEquals(emptySet(), ModelManifest.retiredPaths.toSet().intersect(used))
    }
}
