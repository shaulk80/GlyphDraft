package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome

/**
 * A call that is made with the user's own key: the key from the [ApiKeyStore] (stored under [keyId]), the headers, the
 * post with its retries, and the error text for a status that is not 200. [keyName] names the key in messages.
 */
internal class KeyedClient(
    private val keys: ApiKeyStore,
    private val keyId: String,
    private val keyName: String,
    private val poster: HttpPoster,
    private val headersOf: (key: String) -> Map<String, String>,
    private val problemOf: (HttpAnswer) -> String,
) {
    /**
     * Posts the request that [body] makes and gives the body of a 200 answer. [body] is called once the key is known to
     * be usable, so that nothing is prepared for a call that cannot be made; a failure of it is returned as it is.
     * [missingKeyMessage] is what the user is told when no key is stored. The key never appears in a message.
     */
    suspend fun send(url: String, missingKeyMessage: String, body: () -> Outcome<String>): Outcome<String> {
        val key =
            when (val usable = keys.usableKey(keyId, keyName, missingKeyMessage)) {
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
