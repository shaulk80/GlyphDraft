package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.engine.translation.JsonReader
import java.net.HttpURLConnection

internal const val TOO_MANY_REQUESTS = 429
private val SERVER_ERRORS = 500..599
private val VISIBLE = '!'..'~'

/**
 * The key stored under [keyId], ready to go into a header. [keyName] and [step] are for the problem when there is none, or
 * one that cannot be right. The key never appears in a problem.
 */
internal suspend fun ApiKeyStore.usableKey(keyId: String, keyName: String, step: OnlineStep): Outcome<String> {
    val key =
        when (val loaded = load(keyId)) {
            is Outcome.Failure -> return loaded
            is Outcome.Success -> loaded.value ?: return Outcome.Failure(ApiKeyProblem.Missing(keyName, step))
        }

    // Checked here because the connection puts a header value that it rejects into its exception, key and all.
    if (key.any { it !in VISIBLE }) {
        return Outcome.Failure(ApiKeyProblem.Malformed(keyName))
    }

    return Outcome.Success(key)
}

/** An answer with a status other than 200, to a request that was made with [key]. */
internal class RefusedAnswer(answer: HttpAnswer, key: String) {
    val status: Int = answer.status

    /** Not for a problem as it is: it may repeat the key. */
    val body: String = answer.body

    /** What the service says of it, without the key, should it have repeated it; null when it says nothing. */
    val said: String? = errorFieldOf(body, "message")?.replace(key, "(key)")
}

/** Posts [body] and gives the body of a 200 answer. Any other status is a failure with what [problemOf] makes of it. */
internal suspend fun HttpPoster.answerBody(
    url: String,
    headers: Map<String, String>,
    body: ByteArray,
    key: String,
    problemOf: (RefusedAnswer) -> Problem,
): Outcome<String> {
    val answer =
        when (val posted = post(url, headers, body)) {
            is Outcome.Failure -> return posted
            is Outcome.Success -> posted.value
        }

    if (answer.status != HttpURLConnection.HTTP_OK) {
        return Outcome.Failure(problemOf(RefusedAnswer(answer, key)))
    }

    return Outcome.Success(answer.body)
}

/** What a status other than 200 means; the services use the statuses alike. */
internal fun statusProblem(vendor: String, answer: RefusedAnswer): Problem =
    when (answer.status) {
        HttpURLConnection.HTTP_UNAUTHORIZED -> OnlineProblem.KeyRefused(vendor)
        HttpURLConnection.HTTP_PAYMENT_REQUIRED -> OnlineProblem.Billing(vendor, answer.said)
        TOO_MANY_REQUESTS -> OnlineProblem.TooManyRequests(vendor, answer.said)
        in SERVER_ERRORS -> OnlineProblem.Busy(vendor, answer.status)
        else -> OnlineProblem.Rejected(vendor, answer.status, answer.said)
    }

internal fun unreadableAnswer(vendor: String, cause: Throwable? = null): Outcome.Failure =
    Outcome.Failure(OnlineProblem.AnswerUnreadable(vendor), cause)

/** The member [name] of the `error` object of an error answer; null when [body] holds none. */
internal fun errorFieldOf(body: String, name: String): String? = errorOf(body)?.get(name) as? String

/** The `error` object of an error answer; null when [body] holds none. */
internal fun errorOf(body: String): Map<*, *>? = jsonObjectOf(body)?.get("error") as? Map<*, *>

/** The object in the answer of [vendor] to a request that succeeded; a failure when [body] holds none. */
internal fun answerObjectOf(vendor: String, body: String): Outcome<Map<*, *>> {
    val parsed =
        when (val read = JsonReader.parse(body)) {
            is Outcome.Failure -> return unreadableAnswer(vendor, read.cause)
            is Outcome.Success -> read.value
        }
    val answer = parsed as? Map<*, *> ?: return unreadableAnswer(vendor)

    return Outcome.Success(answer)
}

/** The objects of the JSON array [value]; none when it is no array. */
internal fun objectsOf(value: Any?): List<Map<*, *>> = (value as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()

/** [body] as a JSON object; null when it is none. */
internal fun jsonObjectOf(body: String): Map<*, *>? = (JsonReader.parse(body) as? Outcome.Success)?.value as? Map<*, *>
