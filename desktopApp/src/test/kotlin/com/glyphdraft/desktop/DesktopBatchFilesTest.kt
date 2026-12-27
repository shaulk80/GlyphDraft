package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.batch.BatchFile
import com.glyphdraft.ui.batch.ChosenFiles
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class DesktopBatchFilesTest {
    private val dir = Files.createTempDirectory("glyphdraft-batch-files")
    private val log = FileLog(dir.resolve("logs").resolve("glyphdraft.log"))
    private val chooser = FakeChooser()
    private val sources =
        DesktopSources(
            DesktopImagePicker(chooser, log, Dispatchers.Unconfined),
            DesktopAudioPicker(chooser, log, Dispatchers.Unconfined),
        )
    private val batch = DesktopBatchFiles(chooser, sources, log, Dispatchers.Unconfined)

    private fun fileNamed(name: String): Path = Files.write(dir.resolve(name), byteArrayOf(1, 2, 3))

    private fun from(vararg paths: Path): ChosenFiles = runBlocking { batch.from(paths.toList()) }

    private fun opened(file: BatchFile): Outcome<Source> = runBlocking { file.open() }

    @Test
    fun imagesAndAudioAreTakenAndTheRestIsNamed() {
        val folder = Files.createDirectory(dir.resolve("folder.png"))

        val chosen = from(fileNamed("Scan.PNG"), fileNamed("budget.xlsx"), fileNamed("talk.mp3"), folder, fileNamed("README"))

        assertEquals(listOf("Scan.PNG" to InputKind.Image, "talk.mp3" to InputKind.Audio), chosen.files.map { it.name to it.kind })
        assertEquals(listOf("budget.xlsx", "folder.png", "README"), chosen.leftOut)
        assertEquals(listOf<Long?>(3, 3), chosen.files.map { it.sizeBytes })
    }

    @Test
    fun aFileIsReadOnlyWhenItIsOpened() {
        val path = fileNamed("scan.png")
        val (image, audio) = from(path, fileNamed("talk.wav")).files
        Files.write(path, byteArrayOf(4))

        assertContentEquals(byteArrayOf(4), assertIs<Source.Image>(assertIs<Outcome.Success<Source>>(opened(image)).value).input.bytes)
        assertEquals("talk.wav", assertIs<Outcome.Success<Source>>(opened(audio)).value.name)

        Files.delete(path)
        assertIs<FileProblem.Unreadable>(assertIs<Outcome.Failure>(opened(image)).problem)
    }

    @Test
    fun aFileIsKnownByItsPlaceNotByItsName() {
        val other = Files.createDirectory(dir.resolve("other"))
        val scan = fileNamed("scan.png")
        val gone = dir.resolve("gone.png")

        val ids = from(scan, other.resolve("..").resolve("scan.png"), Files.write(other.resolve("scan.png"), byteArrayOf(1)), gone).files.map { it.id }

        assertEquals(ids[0], ids[1])
        assertNotEquals(ids[0], ids[2])
        assertEquals(gone.toAbsolutePath().toString(), ids[3])
    }

    @Test
    fun theDialogsAskForAllKindsOfFilesAndForAFolder() =
        runBlocking {
            chooser.several = listOf(fileNamed("a.png"), fileNamed("b.mp3"))
            chooser.folder = dir

            val files = assertIs<Outcome.Success<ChosenFiles?>>(batch.chooseFiles()).value

            assertEquals(listOf("a.png", "b.mp3"), files?.files?.map { it.name })
            assertEquals(DesktopImagePicker.IMAGE_EXTENSIONS + DesktopAudioPicker.AUDIO_EXTENSIONS, chooser.extensions)
            assertEquals<Outcome<String?>>(Outcome.Success(dir.toString()), batch.chooseFolder(dir.parent.toString()))
            assertEquals(dir.parent, chooser.startFolder)
        }

    @Test
    fun aFolderThatIsGoneIsNotShown() {
        val gone = dir.resolve("gone")

        val outcome = runBlocking { batch.openFolder(gone.toString()) }

        assertEquals(gone.toString(), assertIs<FileProblem.FolderNotOpened>(assertIs<Outcome.Failure>(outcome).problem).folder)
    }

    @Test
    fun cancelIsNullAndAFailureIsPassedOn() =
        runBlocking {
            assertEquals<Outcome<Any?>>(Outcome.Success(null), batch.chooseFiles())
            assertEquals<Outcome<Any?>>(Outcome.Success(null), batch.chooseFolder(current = null))

            val failure = Outcome.Failure("no dialog available")
            chooser.failure = failure
            assertEquals<Outcome<Any?>>(failure, batch.chooseFiles())
            assertEquals<Outcome<Any?>>(failure, batch.chooseFolder(current = null))
        }
}
