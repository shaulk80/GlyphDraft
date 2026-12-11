package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.HandwritingPage
import com.glyphdraft.engine.ocr.handwriting.HandwritingPages
import com.glyphdraft.engine.ocr.handwriting.HandwritingScore
import com.glyphdraft.engine.ocr.handwriting.LetterCase
import com.glyphdraft.engine.ocr.handwriting.Source
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking

/**
 * Reads fixtures through the real Claude API with the app's engine and prints the character error rate of each page.
 * Every page costs money (about 1.1 US cents at the list price of 2026-11-29), so it runs only when asked, never on CI:
 * `$env:GLYPHDRAFT_ONLINE_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealAnthropicReadTest*"`
 * with the key in `CLAUDE_API_KEY`. `GLYPHDRAFT_ONLINE_PAGES` names the pages, comma separated: handwriting fixtures,
 * printed fixtures, or `real` for all handwritten pages by a person. `GLYPHDRAFT_ONLINE_CORRECT=1` asks for the
 * corrected text too (about 1.7 US cents per page) and prints it. The prices are those of the default model;
 * `GLYPHDRAFT_ONLINE_MODEL` names another one by its id. Accuracy never fails the test; an answer that is not
 * a reading, or has no corrected text when one was asked for, does.
 */
class RealAnthropicReadTest {
    private val key = System.getenv("CLAUDE_API_KEY")
    private val correct = System.getenv("GLYPHDRAFT_ONLINE_CORRECT") == "1"
    private val model by lazy { onlineTestModel(OnlineReaderList.Anthropic.models) }
    private val engine by lazy {
        AnthropicOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), EnvironmentKey(), TextLanguageDetector(), model = model)
    }

    @Test
    fun thePagesAreReadAndTheirErrorRatesPrinted() {
        if (!asked()) {
            return
        }

        val handwriting = HandwritingPages.load()
        val wanted = System.getenv("GLYPHDRAFT_ONLINE_PAGES") ?: DEFAULT_PAGES
        val names =
            if (wanted == "real") {
                handwriting.filter { it.source == Source.REAL }.map { it.name }
            } else {
                wanted.split(',').map { it.trim() }
            }

        for (name in names) {
            read(name, handwriting.firstOrNull { it.name == name })
        }
    }

    @Test
    fun aBlankImageHoldsNoText() {
        if (!asked()) {
            return
        }

        val blank = BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB)
        blank.createGraphics().apply { fillRect(0, 0, blank.width, blank.height) }.dispose()
        val bytes = ByteArrayOutputStream()
        ImageIO.write(blank, "png", bytes)

        val outcome = runBlocking { engine.recognize(ImageInput("blank.png", bytes.toByteArray()), null) }

        assertEquals(OnDeviceOcrEngine.NO_TEXT, assertIs<Outcome.Failure>(outcome, "$outcome").message)
    }

    private fun asked(): Boolean {
        val asked = System.getenv("GLYPHDRAFT_ONLINE_TESTS") == "1" && !key.isNullOrBlank()
        if (!asked) {
            println("RealAnthropicReadTest: skipped; it needs GLYPHDRAFT_ONLINE_TESTS=1 and CLAUDE_API_KEY.")
        }

        return asked
    }

    /** [page] is null for a printed fixture, which lies one folder up. */
    private fun read(name: String, page: HandwritingPage?) {
        val image = page?.image ?: File(TestModels.fixtures, "$name.png")
        val expected = page?.expected ?: File(TestModels.fixtures, "$name.txt")
        // No language is given, so the printed line also shows what the language is taken to be.
        val outcome = runBlocking { engine.recognize(ImageInput(image.name, image.readBytes()), null, correct) }

        val result = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$name: $outcome").value
        val rate = HandwritingScore.errorRate(expected.readText(Charsets.UTF_8), result.text, page?.letterCase ?: LetterCase.EXACT)
        println("RealAnthropicReadTest: $name with ${model.id}, CER %.1f %%, language %s".format(rate * 100, result.language.code))
        println(result.runningText)
        if (correct) {
            val corrected = assertIs<Outcome.Success<PageText>>(result.corrected, "$name: ${result.corrected}").value
            println("RealAnthropicReadTest: $name corrected")
            println(corrected.runningText)
        }
    }

    private inner class EnvironmentKey : ApiKeyStore {
        override suspend fun load(readerId: String): Outcome<String?> = Outcome.Success(key)

        override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("The test saves no key.")

        override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("The test removes no key.")
    }

    private companion object {
        /** One handwritten page of each real language and one printed page. */
        const val DEFAULT_PAGES = "en-01,ru-05,he-school,de-clean"
    }
}
