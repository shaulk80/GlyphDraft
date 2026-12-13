package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.translation.JsonReader
import java.net.HttpURLConnection

internal const val TOO_MANY_REQUESTS = 429
private val SERVER_ERRORS = 500..599
private val VISIBLE = '!'..'~'

/**
 * The key stored under [keyId], ready to go into a header. [missingKeyMessage] is what the user is told when none is
 * stored; [vendor] names the key in the message for one that cannot be right. The key never appears in a message.
 */
internal suspend fun ApiKeyStore.usableKey(keyId: String, vendor: String, missingKeyMessage: String): Outcome<String> {
    val key =
        when (val loaded = load(keyId)) {
            is Outcome.Failure -> return loaded
            is Outcome.Success -> loaded.value ?: return Outcome.Failure(missingKeyMessage)
        }

    // Checked here because the connection puts a header value that it rejects into its exception, key and all.
    if (key.any { it !in VISIBLE }) {
        return Outcome.Failure("The $vendor API key holds characters that a key cannot have. Enter it again.")
    }

    return Outcome.Success(key)
}

/**
 * Posts [body] and gives the body of a 200 answer. Any other status is a failure with the text [problemOf] makes of it,
 * and the [key] is taken out of that text, should the server have repeated it.
 */
internal suspend fun HttpPoster.answerBody(
    url: String,
    headers: Map<String, String>,
    body: ByteArray,
    key: String,
    problemOf: (HttpAnswer) -> String,
): Outcome<String> {
    val answer =
        when (val posted = post(url, headers, body)) {
            is Outcome.Failure -> return posted
            is Outcome.Success -> posted.value
        }

    if (answer.status != HttpURLConnection.HTTP_OK) {
        return Outcome.Failure(problemOf(answer).replace(key, "(key)"))
    }

    return Outcome.Success(answer.body)
}

/** What a status other than 200 means, in words for the user; the services use the statuses alike. */
internal fun statusMessage(vendor: String, answer: HttpAnswer): String {
    val said = errorFieldOf(answer.body, "message")?.let { ": $it" }.orEmpty()

    return when (answer.status) {
        HttpURLConnection.HTTP_UNAUTHORIZED -> "$vendor did not accept the API key. Check the key."
        HttpURLConnection.HTTP_PAYMENT_REQUIRED -> "$vendor reports a billing problem with your account$said"
        TOO_MANY_REQUESTS -> "$vendor is limiting the requests of your account. Try again later$said"
        in SERVER_ERRORS -> "$vendor is busy or has a problem (HTTP ${answer.status}). Try again later."
        else -> "$vendor rejected the request (HTTP ${answer.status})$said"
    }
}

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
