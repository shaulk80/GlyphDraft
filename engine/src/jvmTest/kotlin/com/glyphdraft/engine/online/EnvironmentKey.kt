package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome

/** The key store of the tests with the real API: it gives the [key] of the environment and keeps nothing. */
internal class EnvironmentKey(private val key: String?) : ApiKeyStore {
    override suspend fun load(readerId: String): Outcome<String?> = Outcome.Success(key)

    override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("The test saves no key.")

    override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("The test removes no key.")
}
