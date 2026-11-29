package com.glyphdraft.ui.state

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** What the screen knows about the stored API key of a reader. The key itself never gets into the state. */
enum class KeyStatus { Stored, Missing, Unreadable }

/**
 * Keeps [AppState.keys] in step with the [ApiKeyStore]: looks a key up, saves and removes it. The [AppController] owns
 * the coroutine and shows the messages.
 */
internal class ApiKeyFlow(
    private val state: MutableStateFlow<AppState>,
    private val keys: ApiKeyStore,
) {
    suspend fun lookUp(readerId: String) {
        val status =
            when (val loaded = keys.load(readerId)) {
                is Outcome.Success -> if (loaded.value == null) KeyStatus.Missing else KeyStatus.Stored
                is Outcome.Failure -> KeyStatus.Unreadable
            }
        show(readerId, status)
    }

    suspend fun save(readerId: String, key: String): Outcome<Unit> = changed(readerId, KeyStatus.Stored, keys.save(readerId, key))

    suspend fun remove(readerId: String): Outcome<Unit> = changed(readerId, KeyStatus.Missing, keys.remove(readerId))

    /** Shows [status] when the change succeeded; after a failed one the stored key is as it was. */
    private fun changed(readerId: String, status: KeyStatus, outcome: Outcome<Unit>): Outcome<Unit> {
        if (outcome is Outcome.Success) {
            show(readerId, status)
        }

        return outcome
    }

    private fun show(readerId: String, status: KeyStatus) {
        state.update { it.copy(keys = it.keys + (readerId to status)) }
    }
}
