package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome

/**
 * What every call to the Claude Messages API has in common, for the online reader and the online translator: the user's
 * own key from the [ApiKeyStore] (stored under [keyId]), the headers, the post with its retries, and the error text for
 * a status that is not 200. What is asked and what the answer means stays with the caller (`ClaudeMessages`).
 */
internal class ClaudeClient(
    private val keys: ApiKeyStore,
    private val keyId: String,
    private val baseUrl: String = BASE_URL,
    /** What the user knows the call by, in the message for a network failure. */
    subject: String = "online reader",
    private val poster: HttpPoster = HttpPoster(subject),
) {
    /**
     * Posts the request that [body] makes and gives the body of a 200 answer. [body] is called once the key is known to
     * be usable, so that nothing is prepared for a call that cannot be made; a failure of it is returned as it is.
     * [missingKeyMessage] is what the user is told when no key is stored. The key never appears in a message.
     */
    suspend fun send(missingKeyMessage: String, body: () -> Outcome<String>): Outcome<String> {
        val key =
            when (val usable = keys.usableKey(keyId, VENDOR, missingKeyMessage)) {
                is Outcome.Failure -> return usable
                is Outcome.Success -> usable.value
            }
        val request =
            when (val made = body()) {
                is Outcome.Failure -> return made
                is Outcome.Success -> made.value
            }

        return post(key, request)
    }

    private suspend fun post(key: String, body: String): Outcome<String> {
        val headers =
            mapOf(
                "content-type" to "application/json",
                "x-api-key" to key,
                "anthropic-version" to API_VERSION,
                "anthropic-beta" to FALLBACK_BETA,
                "user-agent" to "GlyphDraft",
            )

        return poster.answerBody("$baseUrl/v1/messages", headers, body.toByteArray(Charsets.UTF_8), key) {
            statusMessage(VENDOR, it)
        }
    }

    companion object {
        const val BASE_URL = "https://api.anthropic.com"

        private const val VENDOR = "Anthropic"
        private const val API_VERSION = "2026-10-21"
        private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
    }
}
