package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class ClaudeClientTest {
    private val server = FakeClaudeServer()
    private val keys = FixedKeys(Outcome.Success(KEY))

    @AfterTest
    fun close() = server.close()

    @Test
    fun theRequestGoesToTheMessagesEndpointWithTheKeyAndTheBodyAsGiven() {
        server.answer(FakeClaudeServer.Answer(200, "the answer"))

        val outcome = send()

        assertEquals("the answer", success(outcome))
        val request = server.requests.single()
        assertEquals("POST /v1/messages", "${request.method} ${request.path}")
        assertEquals(BODY, request.body)
        assertEquals(
            listOf(KEY, "2026-10-21", "server-side-fallback-2026-07-01", "application/json", "GlyphDraft"),
            listOf("x-api-key", "anthropic-version", "anthropic-beta", "content-type", "user-agent").map { request.headers[it] },
        )
    }

    @Test
    fun theKeyIsAskedForByTheIdOfItsOwner() {
        server.answer(FakeClaudeServer.Answer(200, ""))

        send()

        assertEquals(listOf(KEY_ID), keys.asked)
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val said = """{"type":"error","error":{"type":"some_error","message":"the reason"}}"""
        val cases =
            listOf(
                ErrorCase(401, said, "Anthropic did not accept the API key. Check the key."),
                ErrorCase(402, said, "Anthropic reports a billing problem with your account: the reason"),
                ErrorCase(400, said, "Anthropic rejected the request (HTTP 400): the reason"),
                ErrorCase(404, "", "Anthropic rejected the request (HTTP 404)"),
                ErrorCase(307, "", "Anthropic rejected the request (HTTP 307)", mapOf("location" to "${server.url}/elsewhere")),
                // The server says that asking again cannot help: a spend limit, for one.
                ErrorCase(429, said, "Anthropic is limiting the requests of your account. Try again later: the reason", mapOf("x-should-retry" to "false")),
                // A long wait is not waited out.
                ErrorCase(529, "", "Anthropic is busy or has a problem (HTTP 529). Try again later.", mapOf("retry-after" to "3600")),
            )

        for (case in cases) {
            server.requests.clear()
            server.answer(FakeClaudeServer.Answer(case.status, case.body, case.headers))

            assertEquals(case.message, failure(send()), "status ${case.status}")
            assertEquals(1, server.requests.size, "status ${case.status}")
        }
    }

    @Test
    fun aBusyServerIsAskedThreeTimesAtMost() {
        val busy = FakeClaudeServer.Answer(529, "", mapOf("retry-after" to "0"))
        val limited = FakeClaudeServer.Answer(429, "", mapOf("retry-after" to "0"))

        server.answer(busy, limited, FakeClaudeServer.Answer(200, "at last"))
        assertEquals("at last", success(send()))
        assertEquals(3, server.requests.size)

        server.requests.clear()
        server.answer(busy, busy, busy, FakeClaudeServer.Answer(200, "too late"))
        assertEquals("Anthropic is busy or has a problem (HTTP 529). Try again later.", failure(send()))
        assertEquals(3, server.requests.size)
    }

    @Test
    fun nothingIsSentWithoutAUsableKeyOrBody() {
        val broken = "sk-secret\nsecond line"
        val fine: Outcome<String> = Outcome.Success(BODY)
        val cases =
            listOf(
                SendCase(Outcome.Success(null), fine, MISSING_KEY),
                SendCase(Outcome.Failure("Cannot read the stored API key."), fine, "Cannot read the stored API key."),
                SendCase(Outcome.Success(broken), fine, "The Anthropic API key holds characters that a key cannot have. Enter it again."),
                SendCase(Outcome.Success(KEY), Outcome.Failure("No such page."), "No such page."),
            )

        for (case in cases) {
            val outcome = runBlocking { client(FixedKeys(case.key)).send(MISSING_KEY) { case.body } }

            assertEquals(case.message, failure(outcome))
            assertFalse(broken in outcome.toString())
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun theBodyIsNotMadeWithoutAUsableKey() {
        var made = false

        runBlocking {
            client(FixedKeys(Outcome.Success(null))).send(MISSING_KEY) {
                made = true
                Outcome.Success(BODY)
            }
        }

        assertFalse(made)
    }

    @Test
    fun anErrorMessageThatRepeatsTheKeyIsShownWithoutIt() {
        server.answer(FakeClaudeServer.Answer(400, """{"error":{"message":"bad header $KEY"}}"""))

        assertEquals("Anthropic rejected the request (HTTP 400): bad header (key)", failure(send()))
    }

    @Test
    fun anUnreachableServerIsAFailure() {
        server.close()

        assertEquals("The online reader did not answer. Check the network connection and try again.", failure(send()))
    }

    @Test
    fun aCancelledCallDoesNotWaitForTheAnswer() {
        server.answer(FakeClaudeServer.Answer(200, "", stalls = true))

        runBlocking {
            val calling = launch(Dispatchers.Default) { client(keys).send(MISSING_KEY) { Outcome.Success(BODY) } }
            assertTrue(server.stalled.await(WAIT_SECONDS, TimeUnit.SECONDS))

            withTimeout(WAIT_SECONDS * 1000) { calling.cancelAndJoin() }
        }
    }

    private fun client(store: ApiKeyStore) = ClaudeClient(store, KEY_ID, server.url)

    private fun send(): Outcome<String> = runBlocking { client(keys).send(MISSING_KEY) { Outcome.Success(BODY) } }

    private fun success(outcome: Outcome<String>) = assertIs<Outcome.Success<String>>(outcome, "$outcome").value

    private fun failure(outcome: Outcome<String>) = assertIs<Outcome.Failure>(outcome, "$outcome").message

    private class SendCase(val key: Outcome<String?>, val body: Outcome<String>, val message: String)

    private class ErrorCase(val status: Int, val body: String, val message: String, val headers: Map<String, String> = emptyMap())

    private class FixedKeys(private val outcome: Outcome<String?>) : ApiKeyStore {
        val asked = ArrayList<String>()

        override suspend fun load(readerId: String): Outcome<String?> {
            asked.add(readerId)
            return outcome
        }

        override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("not used")

        override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("not used")
    }

    private companion object {
        const val KEY = "sk-ant-test-key"
        const val KEY_ID = "anthropic"
        const val BODY = """{"the":"request"}"""
        const val MISSING_KEY = "Enter your key."
        const val WAIT_SECONDS = 10L
    }
}
