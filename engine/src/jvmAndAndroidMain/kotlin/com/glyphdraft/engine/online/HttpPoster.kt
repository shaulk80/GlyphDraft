package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.detail
import com.glyphdraft.engine.net.isUnreachable
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/** What a server answered; any status, an error status included. */
internal class HttpAnswer(
    val status: Int,
    val body: String,
    /** The `retry-after` header in seconds, when the server sent one. */
    val retryAfterSeconds: Long?,
    /** False when the server said that asking again cannot help (`x-should-retry`). */
    val mayRetry: Boolean,
)

/** When a busy or failing server is asked again. */
internal class RetryRules(
    /** Requests in all, the first one included. */
    val attempts: Int = 3,
    /** A longer wait is the user's decision: the answer is reported instead. */
    val longestPause: Duration = 30.seconds,
    /** How long the server asks to wait. A service that says it in the body reads it there. */
    val askedPause: (HttpAnswer) -> Duration? = { it.retryAfterSeconds?.seconds },
)

/**
 * Posts a request body over `HttpURLConnection`, which is the same on the JVM and on Android and adds no dependency.
 * A busy or failing server is asked again, as [retries] say. A request that got no answer is not sent again,
 * because the server may have worked on it, and billed it.
 *
 * Each attempt runs in a coroutine of its own, as in `FileDownloader`: a blocked socket read cannot be interrupted, so
 * a cancelled caller is released at once and the request ends by itself, at the latest at the read timeout.
 */
internal class HttpPoster(
    /** What the calls are for, which the user is told when they fail. */
    private val step: OnlineStep,
    private val connectTimeoutMillis: Int = CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = READ_TIMEOUT_MILLIS,
    private val retries: RetryRules = RetryRules(),
) {
    private val requests = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** A failure only when there is no answer at all. Header values must be free of control characters. */
    suspend fun post(url: String, headers: Map<String, String>, body: ByteArray): Outcome<HttpAnswer> {
        var attempt = 1
        while (true) {
            val outcome = attempt(url, headers, body)
            val pause = (outcome as? Outcome.Success)?.let { pauseBeforeRetry(it.value, attempt) } ?: return outcome
            delay(pause)
            attempt++
        }
    }

    private suspend fun attempt(url: String, headers: Map<String, String>, body: ByteArray): Outcome<HttpAnswer> {
        val request = requests.async { send(url, headers, body) }
        try {
            return request.await()
        } catch (e: CancellationException) {
            request.cancel()
            throw e
        }
    }

    /** Null when [answer] is the final one. */
    private fun pauseBeforeRetry(answer: HttpAnswer, attempt: Int): Duration? {
        if (attempt >= retries.attempts || !answer.mayRetry || answer.status !in BUSY) {
            return null
        }

        val asked = retries.askedPause(answer) ?: return attempt.seconds

        return if (asked <= retries.longestPause) asked else null
    }

    private fun send(url: String, headers: Map<String, String>, body: ByteArray): Outcome<HttpAnswer> {
        try {
            val connection = URI.create(url).toURL().openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = connectTimeoutMillis
                connection.readTimeout = readTimeoutMillis
                connection.requestMethod = "POST"
                connection.doOutput = true
                // The headers hold the API key, which must not follow a redirect to another address.
                connection.instanceFollowRedirects = false
                // A body of known length is streamed, and then the connection never sends it a second time by itself.
                connection.setFixedLengthStreamingMode(body.size)
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                connection.outputStream.use { it.write(body) }
                return Outcome.Success(answerOf(connection))
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            return Outcome.Failure(problemOf(e), e)
        }
    }

    private fun answerOf(connection: HttpURLConnection): HttpAnswer {
        val status = connection.responseCode
        val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) connection.inputStream else connection.errorStream

        return HttpAnswer(
            status = status,
            body = stream?.use { read(it) }.orEmpty(),
            retryAfterSeconds = connection.getHeaderField("retry-after")?.toLongOrNull(),
            mayRetry = connection.getHeaderField("x-should-retry") != "false",
        )
    }

    /** At most [MAX_ANSWER_BYTES]; a longer answer is cut there and then cannot be parsed. */
    private fun read(stream: InputStream): String {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (bytes.size() < MAX_ANSWER_BYTES) {
            val count = stream.read(buffer)
            if (count < 0) {
                break
            }
            bytes.write(buffer, 0, count)
        }

        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun problemOf(e: IOException): Problem {
        if (e.isUnreachable()) {
            return OnlineProblem.NoAnswer(step)
        }

        return OnlineProblem.RequestFailed(step, e.detail)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 15_000

        /** The longest reading of the fixtures took 12 seconds; a page with much more text takes longer. */
        const val READ_TIMEOUT_MILLIS = 180_000
        const val BUFFER_SIZE = 16 * 1024
        const val MAX_ANSWER_BYTES = 4 * 1024 * 1024

        /** Too many requests, and the server errors that come before any work is done or after a failed one. */
        val BUSY = setOf(429, 500, 502, 503, 504, 529)
    }
}
