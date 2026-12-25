package com.glyphdraft.engine

import com.glyphdraft.core.Outcome
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Creates [target] and names it in the system property [property], which [library] reads when it unpacks its natives. */
internal fun unpackInto(target: Path, property: String, library: String): Outcome<Path> {
    try {
        Files.createDirectories(target)
    } catch (e: IOException) {
        return Outcome.Failure("Cannot create the $library folder $target: ${e.message}", e)
    }

    System.setProperty(property, target.toAbsolutePath().toString())
    return Outcome.Success(target)
}
