package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome

/**
 * What every call to the Claude Messages API has in common, for the online reader and the online translator: the address,
 * the headers and the problems, over a [KeyedClient] with the key stored under [keyId]. What is asked and what the
 * answer means stays with the caller (`ClaudeMessages`).
 */
internal class ClaudeClient(
    keys: ApiKeyStore,
    keyId: String,
    private val baseUrl: String = BASE_URL,
    step: OnlineStep = OnlineStep.Reading,
    poster: HttpPoster = HttpPoster(step),
) {
    private val client = KeyedClient(keys, keyId, VENDOR, step, poster, ::headers) { statusProblem(VENDOR, it) }

    /** As [KeyedClient.send], to the Messages endpoint. */
    suspend fun send(body: () -> Outcome<String>): Outcome<String> = client.send("$baseUrl/v1/messages", body)

    private fun headers(key: String): Map<String, String> =
        mapOf(
            "content-type" to "application/json",
            "x-api-key" to key,
            "anthropic-version" to API_VERSION,
            "anthropic-beta" to FALLBACK_BETA,
            "user-agent" to "GlyphDraft",
        )

    companion object {
        const val BASE_URL = "https://api.anthropic.com"
        const val VENDOR = "Anthropic"

        private const val API_VERSION = "2026-10-21"
        private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
    }
}
