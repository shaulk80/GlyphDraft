package com.glyphdraft.engine.keys

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.settings.PropertiesFile
import java.nio.file.Path
import java.util.Properties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The API keys in a file of their own in the data folder (`keys.properties`), one line per online reader, protected as
 * the platform's [protection] does it. Failures go to the log; neither they nor the problems hold a key.
 */
class FileApiKeyStore(
    file: Path,
    private val protection: KeyProtection,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ApiKeyStore {
    private val properties = PropertiesFile(file)

    // A change reads the file and writes it again, so two changes must not overlap.
    private val lock = Mutex()

    override suspend fun load(readerId: String): Outcome<String?> =
        locked(ApiKeyProblem.Unreadable) {
            when (val read = properties.read()) {
                is Outcome.Failure -> read
                is Outcome.Success -> {
                    val stored = read.value.getProperty(readerId)
                    if (stored == null) {
                        Outcome.Success(null)
                    } else {
                        protection.open(stored)
                    }
                }
            }
        }

    override suspend fun save(readerId: String, key: String): Outcome<Unit> {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            return Outcome.Failure(ApiKeyProblem.Empty)
        }

        return locked(ApiKeyProblem.NotSaved) {
            when (val sealed = protection.seal(trimmed)) {
                is Outcome.Failure -> sealed
                is Outcome.Success -> change { it.setProperty(readerId, sealed.value) }
            }
        }
    }

    override suspend fun remove(readerId: String): Outcome<Unit> =
        locked(ApiKeyProblem.NotRemoved) {
            change { it.remove(readerId) }
        }

    override suspend fun sealStored(): Outcome<Unit> =
        locked(ApiKeyProblem.NotSaved) {
            when (val read = properties.read()) {
                is Outcome.Failure -> read
                is Outcome.Success -> sealAll(read.value)
            }
        }

    /** Writes the file again when [stored] holds values of an earlier form; when one cannot be sealed, all stay as they are. */
    private fun sealAll(stored: Properties): Outcome<Unit> {
        val earlier = stored.stringPropertyNames().filterNot { protection.isSealed(stored.getProperty(it)) }
        if (earlier.isEmpty()) {
            return Outcome.Success(Unit)
        }

        for (readerId in earlier) {
            when (val sealed = protection.seal(stored.getProperty(readerId))) {
                is Outcome.Failure -> return sealed
                is Outcome.Success -> stored.setProperty(readerId, sealed.value)
            }
        }
        val written = properties.write(stored, protection::restrict)
        if (written is Outcome.Success) {
            log.info("Encrypted the stored API keys of an earlier version: ${earlier.size}")
        }

        return written
    }

    private fun change(edit: (Properties) -> Unit): Outcome<Unit> =
        when (val read = properties.read()) {
            is Outcome.Failure -> read
            is Outcome.Success -> {
                edit(read.value)
                properties.write(read.value, protection::restrict)
            }
        }

    /** Runs [action] off the calling thread, one at a time; a failure is logged and told to the user as [problem]. */
    private suspend fun <T> locked(problem: Problem, action: () -> Outcome<T>): Outcome<T> =
        lock.withLock {
            withContext(dispatcher) {
                when (val outcome = action()) {
                    is Outcome.Success -> outcome
                    is Outcome.Failure -> {
                        report(outcome)
                        Outcome.Failure(problem, outcome.cause)
                    }
                }
            }
        }

    private fun report(failure: Outcome.Failure) {
        val cause = failure.cause
        if (cause == null) {
            log.info(failure.message)
        } else {
            log.error(failure.message, cause)
        }
    }
}
