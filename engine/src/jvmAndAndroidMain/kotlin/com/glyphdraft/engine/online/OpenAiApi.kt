package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Problem

/** What every call to the API of OpenAI has in common, for speech, reading and translating. */
internal object OpenAiApi {
    /** The id of the service in every provider list, so that one key serves every step. */
    const val ID = "openai"
    const val VENDOR = "OpenAI"
    const val BASE_URL = "https://api.openai.com"

    private const val NO_CREDIT = "insufficient_quota"

    /** A client for the calls that send JSON; [step] is what the calls are for. */
    fun jsonClient(keys: ApiKeyStore, step: OnlineStep): KeyedClient =
        KeyedClient(keys, ID, VENDOR, step, HttpPoster(step), { headers(it, "application/json") }, ::problemOf)

    /** Where reading and translating are asked. */
    fun responsesUrlOf(baseUrl: String): String = "$baseUrl/v1/responses"

    fun headers(key: String, contentType: String): Map<String, String> =
        mapOf(
            "content-type" to contentType,
            "authorization" to "Bearer $key",
            "user-agent" to "GlyphDraft",
        )

    /** An account without credit is answered like too many requests, but waiting does not help it. */
    fun problemOf(answer: RefusedAnswer): Problem {
        if (errorFieldOf(answer.body, "code") == NO_CREDIT) {
            return OnlineProblem.NoCredit(VENDOR)
        }

        return statusProblem(VENDOR, answer)
    }
}
