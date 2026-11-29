package com.glyphdraft.engine.ocr

import com.glyphdraft.engine.models.ModelManifest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadQualityTest {
    /** One box of 10 line heights (200 by 20 pixels). */
    private val boxes = listOf(lineBox(20.0, 200.0))

    @Test
    fun densityIsCharactersWithoutSpacesPerLineHeightOfAllBoxes() {
        val twoBoxes = listOf(lineBox(20.0, 200.0), lineBox(50.0, 100.0))

        assertEquals(2.0, ReadQuality.density(boxes, "ab cd ef gh ij kl mn op qr st"))
        assertEquals(1.0, ReadQuality.density(twoBoxes, "x".repeat(15)))
        assertEquals(0.0, ReadQuality.density(emptyList(), "text"))
    }

    @Test
    fun paddleReadingsAreJudgedByTheTextPerLineHeightWithALowerBarForIdeographs() {
        // (text, expected low). 10 line heights: the alphabetic bar is 12 characters, the ideographic bar 8.
        val cases =
            listOf(
                "a".repeat(20) to false,
                "a".repeat(12) to false,
                "a".repeat(11) to true,
                ", . 4" to true,
                "" to true,
                "今天天气很好我们一起去公园散步" to false,
                "今天天气很好我们一" to false,
                "今天天气很好我" to true,
                "こんにちは、世界の皆さん" to false,
            )

        for ((text, expectedLow) in cases) {
            assertEquals(expectedLow, ReadQuality.isLowPaddleReading(boxes, text, SURE, ModelManifest.LATIN_CJK), "'$text'")
        }
    }

    @Test
    fun anUnsureReadingOfTheLatinAndCjkRecognizerIsLowQualityWhateverItsLength() {
        // (pack, mean confidence, expected low); the text is long enough for the boxes.
        val cases =
            listOf(
                Triple(ModelManifest.LATIN_CJK, 0.94f, false),
                Triple(ModelManifest.LATIN_CJK, 0.85f, false),
                Triple(ModelManifest.LATIN_CJK, 0.84f, true),
                Triple(ModelManifest.LATIN_CJK, 0.60f, true),
                // The Russian recognizer is this unsure on handwriting it reads usefully.
                Triple(ModelManifest.ESLAV, 0.51f, false),
            )

        for ((pack, confidence, expectedLow) in cases) {
            assertEquals(expectedLow, ReadQuality.isLowPaddleReading(boxes, "a".repeat(20), confidence, pack), "$pack at $confidence")
        }
    }

    @Test
    fun withoutBoxesAReadingIsLowQuality() {
        assertEquals(true, ReadQuality.isLowPaddleReading(emptyList(), "plenty of text here", SURE, ModelManifest.LATIN_CJK))
    }

    @Test
    fun hebrewReadingsAreJudgedByTheTesseractConfidence() {
        val cases = listOf(0.95f to false, 0.6f to false, 0.59f to true, 0.18f to true)

        for ((confidence, expectedLow) in cases) {
            assertEquals(expectedLow, ReadQuality.isLowHebrewReading(confidence), "confidence $confidence")
        }
    }

    private companion object {
        const val SURE = 0.99f
    }
}
