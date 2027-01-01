package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.detail
import com.glyphdraft.core.flatMap
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.io.path.name

/** Locked for as long as the recording beside it is needed. The system drops the lock when the app ends in any way. */
private const val LOCK_NAME = "in-use.lock"

/**
 * The temporary recordings. Each has a folder of its own in [root], with a lock: so a second window of the app can tell
 * the recording of the first from what a crash has left behind. The lock is a file of its own, because on Linux a lock
 * goes when its file is closed anywhere in the process, which the audio player does.
 */
class RecordingFolder(
    private val root: Path,
    private val freeBytes: (Path) -> Long = { Files.getFileStore(it).usableSpace },
) {
    /** A place for a new recording called [name]. The caller deletes it when the recording is not needed any more. */
    internal fun create(name: String): Outcome<RecordingFile> =
        onDisk {
            Files.createDirectories(root)
            val folder = Files.createTempDirectory(root, null)
            when (val lock = lockIn(folder)) {
                null -> Outcome.Failure(RecordingProblem.NotWritten("$folder is in use"))
                else -> Outcome.Success(RecordingFile(folder.resolve(name), lock))
            }
        }

    /**
     * Fails with [RecordingProblem.NoRoom] when the disk is so full that a recording should not start or go on: the
     * system and other programs need some room too.
     */
    internal fun checkRoom(): Outcome<Unit> =
        onDisk {
            Files.createDirectories(root)
            if (freeBytes(root) < LEAST_FREE_BYTES) {
                Outcome.Failure(RecordingProblem.NoRoom)
            } else {
                Outcome.Success(Unit)
            }
        }

    /** Deletes the recordings that nobody uses any more and returns how many there were. */
    fun removeLeftovers(): Outcome<Int> {
        if (!Files.isDirectory(root)) {
            return Outcome.Success(0)
        }

        return onDisk {
            val folders = Files.newDirectoryStream(root) { Files.isDirectory(it) }.use { it.toList() }
            val outcomes = folders.map(::removeUnused)
            // One that cannot be deleted does not keep the others.
            val failure = outcomes.filterIsInstance<Outcome.Failure>().firstOrNull()
            failure ?: Outcome.Success(outcomes.count { it == Outcome.Success(true) })
        }
    }

    /** Success with false when the folder is in use. */
    private fun removeUnused(folder: Path): Outcome<Boolean> =
        onDisk {
            when (val lock = lockIn(folder)) {
                null -> Outcome.Success(false)
                else -> RecordingFile(folder.resolve(LOCK_NAME), lock).delete().flatMap { Outcome.Success(true) }
            }
        }

    companion object {
        /** As much as 27 minutes of sound need. */
        internal const val LEAST_FREE_BYTES = 50L * 1024 * 1024
    }
}

/** The file of one recording, at [path], in a folder that is its own for as long as the [lock] is open. */
internal class RecordingFile(val path: Path, private val lock: FileChannel) {
    /**
     * Deletes the file and its folder. The lock goes last, so that no other process takes the folder up. What cannot be
     * deleted, for example because a player has it open, goes at the next start of the app.
     */
    fun delete(): Outcome<Unit> =
        onDisk {
            val folder = path.parent
            lock.use {
                val files = Files.newDirectoryStream(folder).use { it.toList() }
                files.filter { it.name != LOCK_NAME }.forEach(Files::deleteIfExists)
            }
            Files.deleteIfExists(folder.resolve(LOCK_NAME))
            Files.deleteIfExists(folder)
            Outcome.Success(Unit)
        }
}

private fun <T> onDisk(action: () -> Outcome<T>): Outcome<T> =
    try {
        action()
    } catch (e: IOException) {
        Outcome.Failure(RecordingProblem.NotWritten(e.detail), e)
    }

/** Null when the folder is in use, by this process or by another one. */
private fun lockIn(folder: Path): FileChannel? {
    val channel = FileChannel.open(folder.resolve(LOCK_NAME), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
    var locked = false
    try {
        locked = channel.tryLock() != null
    } catch (_: OverlappingFileLockException) {
        // No fault: this process holds the lock itself, for a recording that it needs.
    } finally {
        if (!locked) {
            channel.close()
        }
    }

    return channel.takeIf { locked }
}
