package com.glyphdraft.core.stub

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome

/** Keeps the API keys in memory only; for tests and for an app without online reading. */
class InMemoryApiKeyStore : ApiKeyStore {
    private val keys = mutableMapOf<String, String>()

    override suspend fun load(readerId: String): Outcome<String?> = Outcome.Success(keys[readerId])

    override suspend fun save(readerId: String, key: String): Outcome<Unit> {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            return Outcome.Failure(ApiKeyProblem.Empty)
        }

        keys[readerId] = trimmed
        return Outcome.Success(Unit)
    }

    override suspend fun remove(readerId: String): Outcome<Unit> {
        keys.remove(readerId)
        return Outcome.Success(Unit)
    }
}
