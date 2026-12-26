package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import java.awt.Color
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * What every online reader has to do, run for each service by a class of its own. What no service does differently is
 * tested once, in [AnthropicOcrEngineTest] (the image, the lines and the language of the text).
 */
abstract class OnlineReaderContract {
    internal val server = FakeServer()
    private val page = ImageInput("page.png", pagePngOf(400, 100))

    /** What the user calls the service. */
    internal abstract val vendor: String

    /** What the user calls its key. */
    internal abstract val keyName: String
    internal abstract val serviceId: String
    internal abstract val modelName: String

    internal abstract fun engine(keys: ApiKeyStore): OcrEngine

    /** An answer of the service that is finished and holds [text]. */
    internal abstract fun finished(text: String, model: String? = null): FakeServer.Answer

    /** The request text of a request body. */
    internal abstract fun promptOf(body: Map<*, *>): String

    @AfterTest
    fun close() = server.close()

    @Test
    fun aRequestForACorrectionAsksForBothTextsAtOnceAndTheAnswerIsSplit() {
        server.answer(finished("I has a dog.\n=== corrected ===\nI have a dog."))

        val result = success(read(correct = true))

        val prompt = promptOf(jsonOf(server.requests.single().body))
        assertTrue(prompt.startsWith("First transcribe all the text in this image"), prompt)
        val corrected: Outcome<PageText> = Outcome.Success(PageText("I have a dog.", "I have a dog."))
        assertEquals(Triple("I has a dog.", corrected, modelName), Triple(result.text, result.corrected, result.onlineModel))
    }

    @Test
    fun withoutACorrectedTextTheTextAsWrittenIsStillReadAndTheServiceNamed() {
        server.answer(finished("I has a dog."))

        val result = success(read(correct = true))

        val missing: Outcome<PageText> = Outcome.Failure(OnlineProblem.NoCorrection(vendor))
        assertEquals("I has a dog." to missing, result.text to result.corrected)
    }

    @Test
    fun anAnswerWithoutTextIsNoReading() {
        for (text in listOf("", " \n")) {
            server.answer(finished(text))

            assertEquals(ImageProblem.NoText, failure(read()), "text '$text'")
        }
    }

    /** Claude answers a picture without text by a sentence unless it has something fixed to say (issue 154). */
    @Test
    fun aRequestAsksForTheMarkWhenThereIsNoText() {
        for (correct in listOf(false, true)) {
            server.answer(finished("Hello"))

            read(correct)

            val prompt = promptOf(jsonOf(server.requests.last().body))
            assertTrue("reply with only the line $NO_TEXT_MARK" in prompt, prompt)
        }
    }

    @Test
    fun anAnswerWithTheMarkForNoTextIsNoReading() {
        val answers =
            listOf(
                NO_TEXT_MARK,
                "===No text===",
                "$NO_TEXT_MARK\n\nThe image shows plain, textured paper.",
                "I can't read any text in this image with confidence.\n\n$NO_TEXT_MARK",
                "$NO_TEXT_MARK\n=== corrected ===\n$NO_TEXT_MARK",
            )

        for (answer in answers) {
            for (correct in listOf(false, true)) {
                server.answer(finished(answer))

                assertEquals(ImageProblem.NoText, failure(read(correct)), "answer '$answer', correct $correct")
            }
        }
    }

    @Test
    fun theMarkForNoTextCountsOnlyOnALineOfItsOwn() {
        val text = "The file says $NO_TEXT_MARK here."
        server.answer(finished(text))

        assertEquals(text, success(read()).text)
    }

    @Test
    fun theMarkInPlaceOfTheCorrectedTextLeavesTheTextAsWritten() {
        server.answer(finished("I has a dog.\n=== corrected ===\n$NO_TEXT_MARK"))

        val result = success(read(correct = true))

        val missing: Outcome<PageText> = Outcome.Failure(OnlineProblem.NoCorrection(vendor))
        assertEquals("I has a dog." to missing, result.text to result.corrected)
    }

    @Test
    fun nothingIsSentWithoutAUsableKeyOrImage() {
        val missing = ApiKeyProblem.Missing(keyName, OnlineStep.Reading)
        val cases =
            listOf(
                Triple(Outcome.Success(null), page, missing),
                Triple(Outcome.Success("key"), ImageInput("notes.txt", "hello".toByteArray()), null),
            )

        for ((key, image, message) in cases) {
            val said = failure(runBlocking { engine(FixedKeys(key)).recognize(image, null) })

            if (message != null) {
                assertEquals(message, said)
            }
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun aPictureOfOneColourIsNotSent() {
        for (colour in listOf(Color.BLACK, Color.WHITE, Color.GRAY)) {
            val picture = ImageInput("plain.png", pngOf(600, 400, colour))

            val said = failure(runBlocking { engine(FixedKeys(Outcome.Success(KEY))).recognize(picture, null) })

            assertEquals(ImageProblem.NoText, said, "$colour")
        }
        assertTrue(server.requests.isEmpty())
    }

    /** Else the paid check of the mark for no text would check nothing. */
    @Test
    fun thePicturesWithoutTextOfTheRealTestsAreSent() {
        for (picture in TextlessPictures.all()) {
            server.answer(finished(NO_TEXT_MARK))

            val said = failure(runBlocking { engine(FixedKeys(Outcome.Success(KEY))).recognize(picture, null) })

            assertEquals(ImageProblem.NoText, said, picture.name)
        }
        assertEquals(TextlessPictures.all().size, server.requests.size)
    }

    @Test
    fun theKeyIsTheOneOfTheService() {
        val keys = FixedKeys(Outcome.Success(KEY))
        server.answer(finished("Hello"))

        runBlocking { engine(keys).recognize(page, null) }

        assertEquals(listOf(serviceId), keys.asked)
    }

    internal fun read(correct: Boolean = false): Outcome<RecognitionResult> =
        runBlocking { engine(FixedKeys(Outcome.Success(KEY))).recognize(page, null, correct) }

    internal fun success(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$outcome").value

    internal fun failure(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Failure>(outcome, "$outcome").problem

    internal companion object {
        const val KEY = "test-key"
        const val NO_TEXT_MARK = "=== no text ==="
    }
}
