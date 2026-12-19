package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.state.Source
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
    private val drop =
        DesktopFileDrop(
            DesktopImagePicker(chooser, log, Dispatchers.Unconfined),
            DesktopAudioPicker(chooser, log, Dispatchers.Unconfined),
            log,
        )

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
        // the dropped files, the start of the message
        val cases =
            listOf(
                listOf(notes) to unknownKindMessage(notes),
                listOf(fileNamed("a.png"), fileNamed("b.png")) to ONE_FILE_MESSAGE,
                emptyList<Path>() to ONE_FILE_MESSAGE,
                listOf(folder) to "Cannot read folder.png",
                listOf(dir.resolve("gone.wav")) to "Cannot read gone.wav",
            )

        for ((files, message) in cases) {
            val failure = assertIs<Outcome.Failure>(dropped(*files.toTypedArray()), "$files")

            assertEquals(message, failure.message.take(message.length), "$files")
        }
    }

    @Test
    fun aDropWithoutFilesIsAFailure() {
        assertIs<Outcome.Failure>(drop.filesIn(StringSelection("only text")))
    }
}
