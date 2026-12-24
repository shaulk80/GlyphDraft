package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Translation
import com.glyphdraft.core.Translator
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * What every online translator has to do with its service, run for each by a class of its own. What no service does
 * differently (parts, markers, the text as data) is tested once, in [AnthropicTranslatorTest].
 */
abstract class OnlineTranslatorContract {
    internal val server = FakeServer()

    /** What the user calls the service. */
    internal abstract val vendor: String

    /** What the user calls its key. */
    internal abstract val keyName: String
    internal abstract val serviceId: String
    internal abstract val modelName: String

    internal abstract fun translator(keys: ApiKeyStore, url: String): Translator

    /** An answer of the service that is finished and holds [text]. */
    internal abstract fun finished(text: String): FakeServer.Answer

    @AfterTest
    fun close() = server.close()

    @Test
    fun theTranslationKeepsTheLayoutOfTheTextAndNamesTheModel() {
        server.answer(finished("<text>\n[1] Привет\n\n[2] мир\n</text>"))

        val translation = success(translate("Hello\n\nworld", Language.English, Language.Russian))

        val route = listOf(Language.English, Language.Russian)
        val expected = Translation("Привет\n\nмир", Language.English, Language.Russian, route, onlineModels = listOf(modelName))
        assertEquals(expected, translation)
    }

    @Test
    fun anAnswerThatDoesNotKeepTheLinesIsAskedForOnceMoreAndThenItIsAFailure() {
        server.answer(finished("Hallo"), finished("Hallo"), finished("[1] never asked"))

        assertEquals(OnlineProblem.LinesNotKept(vendor), failure(translate("Hello")))
        assertEquals(2, server.requests.size)
    }

    @Test
    fun nothingIsSentWithoutAKey() {
        val keys = FixedKeys(Outcome.Success(null))

        val said = failure(runBlocking { translator(keys, server.url).translate("Hello", Language.English, Language.German) })

        assertEquals(ApiKeyProblem.Missing(keyName, OnlineStep.Translation), said)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun theKeyIsTheOneOfTheService() {
        val keys = FixedKeys(Outcome.Success(KEY))
        server.answer(finished("[1] Hallo"))

        runBlocking { translator(keys, server.url).translate("Hello", Language.English, Language.German) }

        assertEquals(listOf(serviceId), keys.asked)
    }

    @Test
    fun aRefusedKeyIsAFailureThatSaysWhatToDo() {
        server.answer(FakeServer.Answer(401, "", mapOf("x-should-retry" to "false")))

        assertEquals(OnlineProblem.KeyRefused(vendor), failure(translate("Hello")))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun aServiceThatDoesNotAnswerIsReportedAsTheOnlineTranslator() {
        val gone = FakeServer()
        val url = gone.url
        gone.close()
        val keys = FixedKeys(Outcome.Success(KEY))

        val said = failure(runBlocking { translator(keys, url).translate("Hello", Language.English, Language.German) })

        assertEquals(OnlineProblem.NoAnswer(OnlineStep.Translation), said)
    }

    internal fun translate(text: String, from: Language = Language.English, to: Language = Language.German): Outcome<Translation> =
        runBlocking { translator(FixedKeys(Outcome.Success(KEY)), server.url).translate(text, from, to) }

    internal fun success(outcome: Outcome<Translation>) = assertIs<Outcome.Success<Translation>>(outcome, "$outcome").value

    internal fun failure(outcome: Outcome<Translation>) = assertIs<Outcome.Failure>(outcome, "$outcome").problem

    internal companion object {
        const val KEY = "test-key"
    }
}
