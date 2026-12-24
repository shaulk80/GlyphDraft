package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Problem
import java.net.HttpURLConnection
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What every call to `generateContent` of the Gemini API has in common, for speech, reading and translating. */
internal object GeminiApi {
    /** The id of the service in every provider list, so that one key serves every step. */
    const val ID = "google"
    const val VENDOR = "Google"

    /** What the user calls the key. */
    const val KEY_NAME = "Gemini"
    const val BASE_URL = "https://generativelanguage.googleapis.com"

    private const val PER_DAY = "PerDay"
    private const val KEY_REASON = "API_KEY_"

    /** A client for the calls that read and translate; [step] is what the calls are for. */
    fun jsonClient(keys: ApiKeyStore, step: OnlineStep): KeyedClient =
        KeyedClient(keys, ID, KEY_NAME, step, HttpPoster(step, retries = RetryRules(askedPause = ::askedPause)), ::headers, ::problemOf)

    fun urlOf(baseUrl: String, model: String): String = "$baseUrl/v1beta/models/$model:generateContent"

    fun headers(key: String): Map<String, String> =
        mapOf(
            "content-type" to "application/json",
            "x-goog-api-key" to key,
            "user-agent" to "GlyphDraft",
        )

    fun problemOf(answer: RefusedAnswer): Problem {
        if (isKeyRefused(answer.body) || answer.status == HttpURLConnection.HTTP_FORBIDDEN) {
            return OnlineProblem.KeyRefused(VENDOR)
        }
        if (answer.status != TOO_MANY_REQUESTS) {
            return statusProblem(VENDOR, answer)
        }
        if (isDailyLimit(answer.body)) {
            return OnlineProblem.DailyLimit(VENDOR)
        }

        // What Google says here is several lines about quotas and links.
        return OnlineProblem.TooManyRequests(VENDOR, said = null)
    }

    /** How long an answer asks to wait; Google says it in the body (`RetryInfo`), not in a header. */
    fun askedPause(answer: HttpAnswer): Duration? =
        detailsOf(answer.body).firstNotNullOfOrNull { detail -> (detail["retryDelay"] as? String)?.let { Duration.parseOrNull(it) } }
            ?: answer.retryAfterSeconds?.seconds

    /** True for the answer to a request over the limit of a day, which waiting a little does not help. */
    private fun isDailyLimit(body: String): Boolean =
        detailsOf(body).any { detail ->
            objectsOf(detail["violations"]).any { (it["quotaId"] as? String)?.contains(PER_DAY) == true }
        }

    /** True when the key is the problem; Google answers a wrong one with HTTP 400, as it does a bad request. */
    private fun isKeyRefused(body: String): Boolean =
        detailsOf(body).any { (it["reason"] as? String)?.startsWith(KEY_REASON) == true }

    private fun detailsOf(body: String): List<Map<*, *>> = objectsOf(errorOf(body)?.get("details"))
}
