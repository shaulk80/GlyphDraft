package com.glyphdraft.engine

import com.glyphdraft.core.Outcome
import java.nio.file.Path

/**
 * Tells JNA (the file dialogs, and DPAPI for the API keys on Windows) to unpack its native library into a folder we choose.
 *
 * Left alone, JNA unpacks it into the system temp folder, and on Windows it stays there until a later start. The
 * property `jna.tmpdir` is read when JNA loads, so call [prepare] before the first use.
 */
object JnaNativeLibraries {
    const val FOLDER_PROPERTY = "jna.tmpdir"

    /** Creates [target], sets [FOLDER_PROPERTY] to it and returns it. */
    fun prepare(target: Path): Outcome<Path> = unpackInto(target, FOLDER_PROPERTY, "JNA")
}
