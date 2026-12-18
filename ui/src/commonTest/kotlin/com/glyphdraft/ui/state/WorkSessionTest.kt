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
            val text = ReadText(letter, result)

            assertEquals(shown, text.shown, "$result")
            assertEquals(shown.runningText, text.working, "$result")
        }
    }

    @Test
    fun anEditChangesTheWorkingTextOfItsVariantOnlyAndNotWhatWasRead() {
        val text = ReadText(letter, corrected).edited("the stove is cold")
        val session = WorkSession(image = letter).withText(text)

        assertEquals("the stove is cold", text.working)
        assertEquals(mended, text.shown)
        assertEquals(true, text.isEdited)
        assertEquals(text.copy(edits = emptyMap()), session.withoutEdits().text)
        assertEquals(written.runningText, session.showing(TextVariant.AsWritten).text?.working)
        assertEquals("the stove is cold", session.showing(TextVariant.AsWritten).showing(TextVariant.Corrected).text?.working)
    }

    @Test
    fun theTextAsItWasReadIsNoEdit() {
        val text = ReadText(letter, plain).edited("something else").edited(written.runningText)

        assertEquals(false, text.isEdited)
        assertEquals(ReadText(letter, plain), text)
    }

    @Test
    fun theTranslationStaysAndIsOutdatedWhenTheTextIsNoLongerTheOneItWasMadeOf() {
        val text = ReadText(letter, corrected)
        val session = WorkSession(image = letter).withText(text).withTranslation(translation, text)

        // what is done, whether the translation is then outdated
        val cases =
            mapOf(
                "nothing" to (session to false),
                "the same variant" to (session.showing(TextVariant.Corrected) to false),
                "the other variant" to (session.showing(TextVariant.AsWritten) to true),
                "back to the first variant" to (session.showing(TextVariant.AsWritten).showing(TextVariant.Corrected) to false),
                "an edit" to (session.editedTo("the stove is cold") to true),
                "an edit and back" to (session.editedTo("the stove is cold").editedTo(mended.runningText) to false),
                "all edits undone" to (session.editedTo("the stove is cold").withoutEdits() to false),
                "an emptied text" to (session.editedTo("") to true),
                "another reading" to (session.withText(ReadText(letter, plain)) to true),
                "another file chosen" to (session.copy(inputKind = InputKind.Audio, audio = recording) to false),
            )

        for ((name, case) in cases) {
            assertEquals(translation, case.first.translation, name)
            assertEquals(case.second, case.first.isOutdated, name)
        }
    }

    @Test
    fun whatIsWrittenIntoAnEmptyTextIsTheUsersOwn() {
        val read = WorkSession(image = letter).withText(ReadText(letter, plain))
        val blankPage = WorkSession(image = letter).withText(ReadText(letter, plain.copy(text = "", runningText = "")))

        // what is written into, where the new text then comes from
        val cases =
            mapOf(
                "nothing" to (WorkSession() to TextOrigin.Typed),
                "the user's own text" to (WorkSession().editedTo("first") to TextOrigin.Typed),
                "a text that was read" to (read to TextOrigin.Image),
                "a text that was read and then emptied" to (read.editedTo("") to TextOrigin.Typed),
                "a page without a text" to (blankPage to TextOrigin.Typed),
            )

        for ((name, case) in cases) {
            val written = case.first.editedTo("new words")

            assertEquals(case.second, written.text?.origin, name)
            assertEquals("new words", written.working, name)
            assertEquals(true, written.hasOwnWords, name)
        }
    }

    @Test
    fun onlyAnImageWhoseLinesWereJoinedHasPageLinesToLookAt() {
        val cases =
            listOf(
                ReadText(letter, plain) to true,
                ReadText(letter, plain.copy(text = plain.runningText)) to false,
                ReadText(recording, plain) to false,
            )

        for ((text, expected) in cases) {
            assertEquals(expected, text.hasPageLines, "$text")
        }
    }

    @Test
    fun aVariantThatTheTextDoesNotHaveIsNotShown() {
        val session = WorkSession(image = letter).withText(ReadText(letter, plain))

        assertSame(session, session.showing(TextVariant.Corrected))
    }

    @Test
    fun onlyADoubtedReadingOfTheChosenImageCanBeRepeated() {
        val doubted = plain.copy(lowQuality = true)
        val session = WorkSession(image = letter).withText(ReadText(letter, doubted))
        val heard = WorkSession(inputKind = InputKind.Audio, audio = recording).withText(ReadText(recording, doubted))

        val cases =
            mapOf(
                "the image that was read" to (session to doubted),
                "a good reading" to (session.withText(ReadText(letter, plain)) to null),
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
