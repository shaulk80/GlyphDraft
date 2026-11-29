package com.glyphdraft.engine.keys

import com.glyphdraft.core.Outcome
import java.nio.file.Path

/**
 * How a platform keeps a stored API key from other users and programs (decision 0024): the desktop restricts the file
 * to its owner, Android encrypts the key.
 */
interface KeyProtection {
    /** Called for the new, still empty key file. */
    fun restrict(file: Path): Outcome<Unit>

    /** [key] as it is written into the file. */
    fun seal(key: String): Outcome<String>

    /** The key of a value that [seal] made. */
    fun open(stored: String): Outcome<String>
}
