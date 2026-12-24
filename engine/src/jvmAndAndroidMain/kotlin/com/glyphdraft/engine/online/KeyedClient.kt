package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem

/**
 * A call that is made with the user's own key: the key from the [ApiKeyStore] (stored under [keyId]), the headers, the
 * post with its retries, and the problem for a status that is not 200. [keyName] is what the user calls the key,
 * and [step] what it is used for here.
 */
internal class KeyedClient(
    private val keys: ApiKeyStore,
    private val keyId: String,
    private val keyName: String,
    private val step: OnlineStep,
    private val poster: HttpPoster,
    private val headersOf: (key: String) -> Map<String, String>,
    private val problemOf: (RefusedAnswer) -> Problem,
) {
    /**
     * Posts the request that [body] makes and gives the body of a 200 answer. [body] is called once the key is known to
     * be usable, so that nothing is prepared for a call that cannot be made; a failure of it is returned as it is.
     * The key never appears in a problem.
     */
    suspend fun send(url: String, body: () -> Outcome<String>): Outcome<String> {
        val key =
            when (val usable = keys.usableKey(keyId, keyName, step)) {
                is Outcome.Failure -> return usable
                is Outcome.Success -> usable.value
            }
        val request =
            when (val made = body()) {
                is Outcome.Failure -> return made
                is Outcome.Success -> made.value
            }

        return poster.answerBody(url, headersOf(key), request.toByteArray(Charsets.UTF_8), key, problemOf)
    }
}
