package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecordingFolderTest {
    private val data: Path = Files.createTempDirectory("glyphdraft-recordings")
    private val root = data.resolve("recordings")

    @AfterTest
    fun cleanUp() {
        data.toFile().deleteRecursively()
    }

    private fun created(name: String): RecordingFile =
        assertIs<Outcome.Success<RecordingFile>>(RecordingFolder(root).create(name)).value.also { Files.write(it.path, byteArrayOf(1)) }

    private fun leftBehind(vararg files: String) {
        val folder = Files.createDirectories(root.resolve("crashed-${files.size}"))
        files.forEach { Files.write(folder.resolve(it), byteArrayOf(1)) }
    }

    @Test
    fun whatACrashLeftIsRemovedAndARecordingInUseStays() {
        val first = created("talk.wav")
        val second = created("talk.wav")
        leftBehind("old.wav", "in-use.lock")
        leftBehind("older.wav")

        assertEquals(Outcome.Success(2), RecordingFolder(root).removeLeftovers())
        assertTrue(Files.exists(first.path))
        assertTrue(Files.exists(second.path))

        assertEquals(Outcome.Success(Unit), first.delete())
        assertFalse(Files.exists(first.path.parent))
        assertEquals(Outcome.Success(0), RecordingFolder(root).removeLeftovers())
        second.delete()
    }

    @Test
    fun aFolderThatWasNeverMadeHasNoLeftovers() {
        assertEquals(Outcome.Success(0), RecordingFolder(root).removeLeftovers())
        assertFalse(Files.exists(root))
    }
}
