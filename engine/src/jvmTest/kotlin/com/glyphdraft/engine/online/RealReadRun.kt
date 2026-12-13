package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.HandwritingPage
import com.glyphdraft.engine.ocr.handwriting.HandwritingPages
import com.glyphdraft.engine.ocr.handwriting.HandwritingScore
import com.glyphdraft.engine.ocr.handwriting.LetterCase
import com.glyphdraft.engine.ocr.handwriting.Source
import java.awt.Color
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.TimeSource
import kotlinx.coroutines.runBlocking

/**
 * Reads fixtures with the app's engine through a real service and prints the character error rate of each page. It does
 * so only with `GLYPHDRAFT_ONLINE_TESTS=1` and the key in [keyVariable]. `GLYPHDRAFT_ONLINE_PAGES` names the pages,
 * comma separated: handwriting fixtures, printed fixtures, or `real` for all handwritten pages by a person.
 * `GLYPHDRAFT_ONLINE_CORRECT=1` asks for the corrected text too and prints it. Accuracy never fails the test; an answer
 * that is not a reading, or has no corrected text when one was asked for, does.
 */
internal class RealReadRun(
    private val test: String,
    private val keyVariable: String,
    private val engineOf: (ApiKeyStore) -> OcrEngine,
) {
    private val key = System.getenv(keyVariable)
    private val correct = System.getenv("GLYPHDRAFT_ONLINE_CORRECT") == "1"

    fun readPages() {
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
        val engine = engineOf(EnvironmentKey(key))

        for (name in names) {
            read(engine, name, handwriting.firstOrNull { it.name == name })
        }
    }

    /** Empty ruled paper: a picture of one colour is not sent at all, so this one has to get past that. */
    fun readAnEmptyPage() {
        if (!asked()) {
            return
        }

        val ruled =
            pngOf(600, 400, Color.WHITE) {
                color = Color.GRAY
                for (y in 40 until 400 step 40) {
                    drawLine(0, y, 600, y)
                }
            }
        val outcome = runBlocking { engineOf(EnvironmentKey(key)).recognize(ImageInput("ruled.png", ruled), null) }

        assertEquals(OnDeviceOcrEngine.NO_TEXT, assertIs<Outcome.Failure>(outcome, "$outcome").message)
    }

    private fun asked(): Boolean {
        val asked = System.getenv("GLYPHDRAFT_ONLINE_TESTS") == "1" && !key.isNullOrBlank()
        if (!asked) {
            println("$test: skipped; it needs GLYPHDRAFT_ONLINE_TESTS=1 and $keyVariable.")
        }

        return asked
    }

    /** [page] is null for a printed fixture, which lies one folder up. */
    private fun read(engine: OcrEngine, name: String, page: HandwritingPage?) {
        val image = page?.image ?: File(TestModels.fixtures, "$name.png")
        val expected = page?.expected ?: File(TestModels.fixtures, "$name.txt")
        val started = TimeSource.Monotonic.markNow()
        // No language is given, so the printed line also shows what the language is taken to be.
        val outcome = runBlocking { engine.recognize(ImageInput(image.name, image.readBytes()), null, correct) }

        val result = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$name: $outcome").value
        val rate = HandwritingScore.errorRate(expected.readText(Charsets.UTF_8), result.text, page?.letterCase ?: LetterCase.EXACT)
        println(
            "$test: $name with ${result.onlineModel}, CER %.1f %%, language %s, %s"
                .format(rate * 100, result.language.code, started.elapsedNow()),
        )
        println(result.runningText)
        if (correct) {
            val corrected = assertIs<Outcome.Success<PageText>>(result.corrected, "$name: ${result.corrected}").value
            println("$test: $name corrected")
            println(corrected.runningText)
        }
    }

    private companion object {
        /** One handwritten page of each real language and one printed page. */
        const val DEFAULT_PAGES = "en-01,ru-05,he-school,de-clean"
    }
}
