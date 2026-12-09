package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import java.net.HttpURLConnection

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
            when (val usable = usableKey(missingKeyMessage)) {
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

    private suspend fun usableKey(missingKeyMessage: String): Outcome<String> {
        val key =
            when (val loaded = keys.load(keyId)) {
                is Outcome.Failure -> return loaded
                is Outcome.Success -> loaded.value ?: return Outcome.Failure(missingKeyMessage)
            }

        // Checked here because the connection puts a header value that it rejects into its exception, key and all.
        if (key.any { it !in VISIBLE }) {
            return Outcome.Failure("The Anthropic API key holds characters that a key cannot have. Enter it again.")
        }

        return Outcome.Success(key)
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
        val answer =
            when (val posted = poster.post("$baseUrl/v1/messages", headers, body.toByteArray(Charsets.UTF_8))) {
                is Outcome.Failure -> return posted
                is Outcome.Success -> posted.value
            }

        if (answer.status != HttpURLConnection.HTTP_OK) {
            return Outcome.Failure(errorOf(answer).replace(key, "(key)"))
        }

        return Outcome.Success(answer.body)
    }

    private fun errorOf(answer: HttpAnswer): String {
        val said = ClaudeMessages.errorMessageOf(answer.body)?.let { ": $it" }.orEmpty()

        return when (answer.status) {
            HttpURLConnection.HTTP_UNAUTHORIZED -> "Anthropic did not accept the API key. Check the key."
            HttpURLConnection.HTTP_PAYMENT_REQUIRED -> "Anthropic reports a billing problem with your account$said"
            TOO_MANY_REQUESTS -> "Anthropic is limiting the requests of your account. Try again later$said"
            in SERVER_ERRORS -> "Anthropic is busy or has a problem (HTTP ${answer.status}). Try again later."
            else -> "Anthropic rejected the request (HTTP ${answer.status})$said"
        }
    }

    companion object {
        const val BASE_URL = "https://api.anthropic.com"

        private const val API_VERSION = "2026-10-21"
        private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
        private const val TOO_MANY_REQUESTS = 429
        private val SERVER_ERRORS = 500..599
        private val VISIBLE = '!'..'~'
    }
}
