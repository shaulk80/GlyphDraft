package com.glyphdraft.engine.keys

import com.glyphdraft.core.Outcome
import java.nio.file.Path

/**
 * How a platform keeps a stored API key from other users and programs (decisions 0024 and 0069): Windows and Android
 * encrypt the key, the desktop restricts the file to its owner.
 */
interface KeyProtection {
    /** Called for the new, still empty key file. */
    fun restrict(file: Path): Outcome<Unit>

    /** [key] as it is written into the file. */
    fun seal(key: String): Outcome<String>

    /** False for a value in the form of an earlier version, which [open] still reads and [seal] would write differently. */
    fun isSealed(stored: String): Boolean = true

    /** The key of a value that [seal] or an earlier version made. */
    fun open(stored: String): Outcome<String>
}
