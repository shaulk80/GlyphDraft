package com.glyphdraft.engine.ocr.handwriting

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** What a report says of a page in which nothing was found. */
internal const val NOTHING_FOUND = "No text was found in the image."

/** The error rate of one reading and why it may stand out: [note] is empty, or says nothing was found or the engine doubted. */
internal data class ScoredReading(val errorRate: Double, val note: String = "")

/**
 * Reads [image] in [language] and scores it against [expected] like the handwriting baseline does. Finding no text is a
 * reading result (everything is missed); any other failure is a broken run and fails the test, naming [name].
 */
internal fun OnDeviceOcrEngine.readAndScore(
    name: String,
    image: ByteArray,
    expected: String,
    language: Language,
    letterCase: LetterCase,
): ScoredReading =
    when (val outcome = runBlocking { recognize(ImageInput(name, image), language) }) {
        is Outcome.Success -> {
            val note = if (outcome.value.lowQuality) "marked low quality" else ""
            ScoredReading(HandwritingScore.errorRate(expected, outcome.value.text, letterCase), note)
        }
        is Outcome.Failure -> {
            assertEquals(ImageProblem.NoText, outcome.problem, "$name could not be read")
            ScoredReading(HandwritingScore.errorRate(expected, "", letterCase), NOTHING_FOUND)
        }
    }
