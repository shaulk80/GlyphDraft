package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore

/** What every call to the API of OpenAI has in common, for speech, reading and translating. */
internal object OpenAiApi {
    /** The id of the service in every provider list, so that one key serves every step. */
    const val ID = "openai"
    const val VENDOR = "OpenAI"
    const val BASE_URL = "https://api.openai.com"

    private const val NO_CREDIT = "insufficient_quota"

    /** A client for the calls that send JSON; [subject] is what the user knows the call by. */
    fun jsonClient(keys: ApiKeyStore, subject: String): KeyedClient =
        KeyedClient(keys, ID, VENDOR, HttpPoster(subject), { headers(it, "application/json") }, ::problemOf)

    /** Where reading and translating are asked. */
    fun responsesUrlOf(baseUrl: String): String = "$baseUrl/v1/responses"

    fun headers(key: String, contentType: String): Map<String, String> =
        mapOf(
            "content-type" to contentType,
            "authorization" to "Bearer $key",
            "user-agent" to "GlyphDraft",
        )

    /** An account without credit is answered like too many requests, but waiting does not help it. */
    fun problemOf(answer: HttpAnswer): String {
        if (errorFieldOf(answer.body, "code") == NO_CREDIT) {
            return "$VENDOR reports that your account has no credit left. Check the billing of your account."
        }

        return statusMessage(VENDOR, answer)
    }
}
