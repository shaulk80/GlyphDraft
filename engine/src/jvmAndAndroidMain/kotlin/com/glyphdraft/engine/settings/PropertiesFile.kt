package com.glyphdraft.engine.settings

import com.glyphdraft.core.Outcome
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * A small properties file that is replaced as a whole: written next to itself first and then moved over the old one, so
 * a crash during a write leaves the previous content intact. Calls block; the stores run them on an I/O dispatcher and
 * report the failures.
 */
internal class PropertiesFile(private val file: Path) {
    /** Empty when there is no file yet. */
    fun read(): Outcome<Properties> {
        val properties = Properties()
        if (!Files.isRegularFile(file)) {
            return Outcome.Success(properties)
        }

        return try {
            properties.load(Files.readAllBytes(file).inputStream().reader(Charsets.UTF_8))
            Outcome.Success(properties)
        } catch (e: IOException) {
            Outcome.Failure("Cannot read $file: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            Outcome.Failure("Cannot parse $file: ${e.message}", e)
        }
    }

    /** [prepare] gets the new file while it is still empty; when it fails, nothing is written. */
    fun write(properties: Properties, prepare: (Path) -> Outcome<Unit> = { Outcome.Success(Unit) }): Outcome<Unit> {
        val temporary = file.resolveSibling(file.fileName.toString() + ".tmp")
        return try {
            Files.createDirectories(file.parent)
            // A left-over file would keep the permissions it was made with.
            Files.deleteIfExists(temporary)
            Files.createFile(temporary)
            when (val prepared = prepare(temporary)) {
                is Outcome.Failure -> {
                    Files.delete(temporary)
                    prepared
                }
                is Outcome.Success -> {
                    Files.write(temporary, serialize(properties))
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
                    Outcome.Success(Unit)
                }
            }
        } catch (e: IOException) {
            Outcome.Failure("Cannot write $file: ${e.message}", e)
        }
    }

    private fun serialize(properties: Properties): ByteArray {
        val output = ByteArrayOutputStream()
        output.writer(Charsets.UTF_8).use { properties.store(it, null) }
        return output.toByteArray()
    }
}
