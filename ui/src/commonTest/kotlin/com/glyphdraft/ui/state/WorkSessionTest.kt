package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

private val letter = Source.Image(ImageInput("letter.jpg", byteArrayOf(1)))
private val recording = Source.Audio(AudioInput("talk.m4a", 1) { Outcome.Failure("never opened") })
private val written = PageText("the stoue\nis hot", "the stoue is hot")
private val mended = PageText("the stove\nis hot", "the stove is hot")
private val plain = RecognitionResult(written.text, Language.English, detected = true, runningText = written.runningText)
private val corrected = plain.copy(corrected = Outcome.Success(mended))
private val translation = Translation("[de]", Language.English, Language.German, listOf(Language.English, Language.German))

class WorkSessionTest {
    @Test
    fun theCorrectedTextIsShownFirstWhenThereIsOne() {
        // result, the text that is shown
        val cases =
            listOf(
                plain to written,
                plain.copy(corrected = Outcome.Failure("No corrected text.")) to written,
                corrected to mended,
            )

        for ((result, shown) in cases) {
            val text = SessionText(letter, result)

            assertEquals(shown, text.shown, "$result")
            assertEquals(shown.runningText, text.working, "$result")
        }
    }

    @Test
    fun anEditChangesTheWorkingTextOfItsVariantOnlyAndNotWhatWasRead() {
        val text = SessionText(letter, corrected).edited("the stove is cold")
        val session = WorkSession(image = letter).withText(text)

        assertEquals("the stove is cold", text.working)
        assertEquals(mended, text.shown)
        assertEquals(true, text.isEdited)
        assertEquals(written.runningText, session.showing(TextVariant.AsWritten).text?.working)
        assertEquals("the stove is cold", session.showing(TextVariant.AsWritten).showing(TextVariant.Corrected).text?.working)
    }

    @Test
    fun theTextAsItWasReadIsNoEdit() {
        val text = SessionText(letter, plain).edited("something else").edited(written.runningText)

        assertEquals(false, text.isEdited)
        assertEquals(SessionText(letter, plain), text)
    }

    @Test
    fun onlyAnotherTextOrVariantDropsTheTranslation() {
        val session = WorkSession(image = letter).withText(SessionText(letter, corrected)).copy(translation = translation)

        // what is done, whether the translation stays
        val cases =
            listOf(
                session.showing(TextVariant.Corrected) to true,
                session.showing(TextVariant.AsWritten) to false,
                session.withText(SessionText(letter, plain)) to false,
                session.copy(inputKind = InputKind.Audio, audio = recording) to true,
            )

        for ((after, stays) in cases) {
            assertEquals(translation.takeIf { stays }, after.translation, "$after")
        }
    }

    @Test
    fun aVariantThatTheTextDoesNotHaveIsNotShown() {
        val session = WorkSession(image = letter).withText(SessionText(letter, plain)).copy(translation = translation)

        assertSame(session, session.showing(TextVariant.Corrected))
    }

    @Test
    fun onlyADoubtedReadingOfTheChosenImageCanBeRepeated() {
        val doubted = plain.copy(lowQuality = true)
        val session = WorkSession(image = letter).withText(SessionText(letter, doubted))
        val heard = WorkSession(inputKind = InputKind.Audio, audio = recording).withText(SessionText(recording, doubted))

        val cases =
            mapOf(
                "the image that was read" to (session to doubted),
                "a good reading" to (session.withText(SessionText(letter, plain)) to null),
                "another image" to (session.copy(image = Source.Image(ImageInput("other.jpg", byteArrayOf(2)))) to null),
                "audio chosen since" to (session.copy(inputKind = InputKind.Audio, audio = recording) to null),
                "text of audio" to (heard to null),
                "nothing read" to (WorkSession(image = letter) to null),
            )

        for ((name, case) in cases) {
            assertEquals(case.second, case.first.doubtedReading, name)
        }
    }
}
