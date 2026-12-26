package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.state.Source
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

private class DroppedFiles(private val files: List<Path>) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.javaFileListFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.javaFileListFlavor

    override fun getTransferData(flavor: DataFlavor): Any = files.map { it.toFile() }
}

class DesktopFileDropTest {
    private val dir = Files.createTempDirectory("glyphdraft-drop")
    private val log = FileLog(dir.resolve("logs").resolve("glyphdraft.log"))
    private val chooser = FakeChooser()
    private val sources =
        DesktopSources(
            DesktopImagePicker(chooser, log, Dispatchers.Unconfined),
            DesktopAudioPicker(chooser, log, Dispatchers.Unconfined),
        )
    private val drop = DesktopFileDrop(sources, DesktopBatchFiles(chooser, sources, log, Dispatchers.Unconfined), log)

    private fun fileNamed(name: String): Path = Files.write(dir.resolve(name), byteArrayOf(1, 2, 3))

    private fun dropped(vararg files: Path): Outcome<Source> =
        runBlocking {
            val taken = assertIs<Outcome.Success<List<Path>>>(drop.filesIn(DroppedFiles(files.toList()))).value
            drop.open(taken)
        }

    @Test
    fun theKindOfInputFollowsTheNameOfTheFile() {
        val image = assertIs<Source.Image>(assertIs<Outcome.Success<Source>>(dropped(fileNamed("Scan.PNG"))).value)
        val audio = assertIs<Source.Audio>(assertIs<Outcome.Success<Source>>(dropped(fileNamed("talk.mp3"))).value)

        assertEquals("Scan.PNG", image.name)
        assertContentEquals(byteArrayOf(1, 2, 3), image.input.bytes)
        assertEquals("talk.mp3", audio.name)
        assertEquals(3L, audio.input.sizeBytes)
    }

    @Test
    fun whatCannotBeOpenedIsToldToTheUser() {
        val notes = fileNamed("notes.pdf")
        val folder = Files.createDirectory(dir.resolve("folder.png"))
        // the dropped files, whether the problem is the right one
        val cases =
            listOf<Pair<List<Path>, (Problem) -> Boolean>>(
                listOf(notes) to { it is FileProblem.UnknownKind && it.name == "notes.pdf" && "png" in it.images && "mp3" in it.audio },
                listOf(fileNamed("a.png"), fileNamed("b.png")) to { it == FileProblem.NotOneDropped },
                emptyList<Path>() to { it == FileProblem.NotOneDropped },
                listOf(folder) to { it is FileProblem.Unreadable && it.name == "folder.png" },
                listOf(dir.resolve("gone.wav")) to { it == FileProblem.Missing("gone.wav") },
            )

        for ((files, isExpected) in cases) {
            val failure = assertIs<Outcome.Failure>(dropped(*files.toTypedArray()), "$files")

            assertTrue(isExpected(failure.problem), "$files: ${failure.problem}")
        }
    }

    @Test
    fun aDropWithoutFilesIsAFailure() {
        assertIs<Outcome.Failure>(drop.filesIn(StringSelection("only text")))
    }
}
