package com.glyphdraft.engine.ocr

import com.glyphdraft.core.Script
import com.glyphdraft.engine.language.TextScripts
import com.glyphdraft.engine.models.ModelManifest

/**
 * Whether a reading looks wrong. The recognizers' own confidence cannot tell alone: the Latin and CJK recognizer reads
 * a printed Russian page as a few commas and dots with a mean confidence of 0.94, as high as some correct readings.
 * What tells there is how much text came out of the boxes the detector found: a line of real text of one height has
 * about two characters per line height in an alphabetic script (measured 1.9 to 3.4 on the fixtures) and about one in
 * Chinese or Japanese (1.07 to 1.6); a recognizer that cannot read the script of a printed page gives up to 0.67.
 *
 * Handwriting it cannot read, above all Hebrew, comes out as long junk in Latin letters, which the density lets pass.
 * There the confidence of that recognizer does tell: 0.60 to 0.75 on handwritten Hebrew against 0.94 and more on every
 * fixture it reads rightly. The Russian recognizer's confidence is not used: it is as low as 0.51 on handwritten
 * Russian that it reads usefully.
 *
 * Hebrew is read by Tesseract, whose mean confidence does separate on print: 0.92 on Hebrew, 0.18 to 0.50 on
 * everything else.
 */
internal object ReadQuality {
    /** Characters per line height under which an alphabetic reading counts as wrong. */
    const val MIN_ALPHABETIC_DENSITY = 1.2

    /** The same for Chinese and Japanese, whose characters are about twice as wide as a letter. */
    const val MIN_IDEOGRAPHIC_DENSITY = 0.8

    /** Mean confidence under which a reading of the Latin and CJK recognizer counts as wrong. */
    const val MIN_LATIN_CJK_CONFIDENCE = 0.85f

    /** Mean Tesseract confidence under which a Hebrew reading counts as wrong. */
    const val MIN_HEBREW_CONFIDENCE = 0.6f

    /** Characters of [text] (spaces not counted) per line height of the detected [boxes]; 0 without boxes. */
    fun density(boxes: List<TextBox>, text: String): Double {
        val lineHeights = boxes.sumOf { it.length / it.thickness.coerceAtLeast(1.0) }
        if (lineHeights <= 0.0) {
            return 0.0
        }

        return text.count { !it.isWhitespace() } / lineHeights
    }

    /** The verdict on the [text] that the recognizer of [packId] read from [boxes] with a mean [confidence]. */
    fun isLowPaddleReading(boxes: List<TextBox>, text: String, confidence: Float, packId: String): Boolean {
        if (packId == ModelManifest.LATIN_CJK && confidence < MIN_LATIN_CJK_CONFIDENCE) {
            return true
        }

        val ideographic = TextScripts.profile(text).dominant in IDEOGRAPHIC
        val minimum = if (ideographic) MIN_IDEOGRAPHIC_DENSITY else MIN_ALPHABETIC_DENSITY
        return density(boxes, text) < minimum
    }

    fun isLowHebrewReading(confidence: Float): Boolean = confidence < MIN_HEBREW_CONFIDENCE

    private val IDEOGRAPHIC = setOf(Script.HAN, Script.JAPANESE)
}
