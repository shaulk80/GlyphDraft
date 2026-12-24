package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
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
    private val server = FakeServer()
    private val keys = FixedKeys(Outcome.Success(KEY))

    @AfterTest
    fun close() = server.close()

    @Test
    fun theRequestGoesToTheMessagesEndpointWithTheKeyAndTheBodyAsGiven() {
        server.answer(FakeServer.Answer(200, "the answer"))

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
        server.answer(FakeServer.Answer(200, ""))

        send()

        assertEquals(listOf(KEY_ID), keys.asked)
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val said = """{"type":"error","error":{"type":"some_error","message":"the reason"}}"""
        val cases =
            listOf(
                ErrorCase(401, said, OnlineProblem.KeyRefused("Anthropic")),
                ErrorCase(402, said, OnlineProblem.Billing("Anthropic", "the reason")),
                ErrorCase(400, said, OnlineProblem.Rejected("Anthropic", 400, "the reason")),
                ErrorCase(404, "", OnlineProblem.Rejected("Anthropic", 404, said = null)),
                ErrorCase(307, "", OnlineProblem.Rejected("Anthropic", 307, said = null), mapOf("location" to "${server.url}/elsewhere")),
                // The server says that asking again cannot help: a spend limit, for one.
                ErrorCase(429, said, OnlineProblem.TooManyRequests("Anthropic", "the reason"), mapOf("x-should-retry" to "false")),
                // A long wait is not waited out.
                ErrorCase(529, "", OnlineProblem.Busy("Anthropic", 529), mapOf("retry-after" to "3600")),
            )

        for (case in cases) {
            server.requests.clear()
            server.answer(FakeServer.Answer(case.status, case.body, case.headers))

            assertEquals(case.problem, failure(send()), "status ${case.status}")
            assertEquals(1, server.requests.size, "status ${case.status}")
        }
    }

    @Test
    fun aBusyServerIsAskedThreeTimesAtMost() {
        val busy = FakeServer.Answer(529, "", mapOf("retry-after" to "0"))
        val limited = FakeServer.Answer(429, "", mapOf("retry-after" to "0"))

        server.answer(busy, limited, FakeServer.Answer(200, "at last"))
        assertEquals("at last", success(send()))
        assertEquals(3, server.requests.size)

        server.requests.clear()
        server.answer(busy, busy, busy, FakeServer.Answer(200, "too late"))
        assertEquals(OnlineProblem.Busy("Anthropic", 529), failure(send()))
        assertEquals(3, server.requests.size)
    }

    @Test
    fun nothingIsSentWithoutAUsableKeyOrBody() {
        val broken = "sk-secret\nsecond line"
        val fine: Outcome<String> = Outcome.Success(BODY)
        val cases =
            listOf(
                SendCase(Outcome.Success(null), fine, ApiKeyProblem.Missing("Anthropic", OnlineStep.Reading)),
                SendCase(Outcome.Failure(ApiKeyProblem.Unreadable), fine, ApiKeyProblem.Unreadable),
                SendCase(Outcome.Success(broken), fine, ApiKeyProblem.Malformed("Anthropic")),
                SendCase(Outcome.Success(KEY), Outcome.Failure(ImageProblem.NoText), ImageProblem.NoText),
            )

        for (case in cases) {
            val outcome = runBlocking { client(FixedKeys(case.key)).send { case.body } }

            assertEquals(case.problem, failure(outcome))
            assertFalse(broken in outcome.toString())
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun theBodyIsNotMadeWithoutAUsableKey() {
        var made = false

        runBlocking {
            client(FixedKeys(Outcome.Success(null))).send {
                made = true
                Outcome.Success(BODY)
            }
        }

        assertFalse(made)
    }

    @Test
    fun anErrorThatRepeatsTheKeyIsToldWithoutIt() {
        // As it is, and with an escape that JSON allows in any text.
        for (key in listOf(KEY, KEY.replace("-", "\\u002d"))) {
            server.answer(FakeServer.Answer(400, """{"error":{"message":"bad header $key"}}"""))

            assertEquals(OnlineProblem.Rejected("Anthropic", 400, "bad header (key)"), failure(send()), key)
        }
    }

    @Test
    fun anUnreachableServerIsAFailure() {
        server.close()

        assertEquals(OnlineProblem.NoAnswer(OnlineStep.Reading), failure(send()))
    }

    @Test
    fun aCancelledCallDoesNotWaitForTheAnswer() {
        server.answer(FakeServer.Answer(200, "", stalls = true))

        runBlocking {
            val calling = launch(Dispatchers.Default) { client(keys).send { Outcome.Success(BODY) } }
            assertTrue(server.stalled.await(WAIT_SECONDS, TimeUnit.SECONDS))

            withTimeout(WAIT_SECONDS * 1000) { calling.cancelAndJoin() }
        }
    }

    private fun client(store: ApiKeyStore) = ClaudeClient(store, KEY_ID, server.url)

    private fun send(): Outcome<String> = runBlocking { client(keys).send { Outcome.Success(BODY) } }

    private fun success(outcome: Outcome<String>) = assertIs<Outcome.Success<String>>(outcome, "$outcome").value

    private fun failure(outcome: Outcome<String>) = assertIs<Outcome.Failure>(outcome, "$outcome").problem

    private class SendCase(val key: Outcome<String?>, val body: Outcome<String>, val problem: Problem)

    private class ErrorCase(val status: Int, val body: String, val problem: Problem, val headers: Map<String, String> = emptyMap())

    private companion object {
        const val KEY = "sk-ant-test-key"
        const val KEY_ID = "anthropic"
        const val BODY = """{"the":"request"}"""
        const val WAIT_SECONDS = 10L
    }
}
