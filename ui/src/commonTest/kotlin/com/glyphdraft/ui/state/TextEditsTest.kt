package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** Undo and Redo of the text in the user's hands. */
class TextEditsTest {
    private val clock = TestTimeSource()
    private val read = ReadText(Source.Image(ImageInput("scan.png", byteArrayOf(1))), RecognitionResult("read", Language.English, detected = true))
    private val state = MutableStateFlow(AppState(session = WorkSession().withText(read)))
    private val edits = TextEdits(state, clock)

    private val session: WorkSession get() = state.value.session

    private fun translated(text: String) {
        val words = checkNotNull(session.text)
        val translation = Translation(text, Language.English, Language.German, listOf(Language.English, Language.German))
        state.value = state.value.copy(session = session.withTranslation(translation, words))
    }

    private fun typeAfterAPause(text: String) {
        clock += 1.seconds
        edits.edit(text)
    }

    @Test
    fun typingWithoutAPauseIsOneStepAndAPauseStartsTheNext() {
        edits.edit("read o")
        clock += 300.milliseconds
        edits.edit("read on")
        typeAfterAPause("read on.")

        edits.undo()
        assertEquals("read on", session.working)
        edits.undo()
        assertEquals("read", session.working)
        assertEquals(false, state.value.canUndo)

        edits.redo()
        edits.redo()
        assertEquals("read on.", session.working)
        assertEquals(false, state.value.canRedo)
    }

    @Test
    fun aChangeAfterUndoForgetsWhatCouldBeDoneAgain() {
        edits.edit("one")
        edits.undo()
        edits.edit("two")

        edits.redo()

        assertEquals("two", session.working)
    }

    /** What may be sent to a translator follows the origin, so it has to come back with the words. */
    @Test
    fun undoBringsBackTheTextWithItsOrigin() {
        typeAfterAPause("")
        typeAfterAPause("my own words")
        assertEquals(TextOrigin.Typed, state.value.textOrigin)

        edits.undo()
        assertEquals("", session.working)
        edits.undo()
        assertEquals(TextOrigin.Image, state.value.textOrigin)
        assertEquals(read, session.text)

        edits.redo()
        edits.redo()
        assertEquals(TypedText("my own words"), session.text)
    }

    @Test
    fun aTranslationStaysThroughUndoExceptWhereClearTookItAway() {
        edits.edit("edited")
        translated("bearbeitet")

        edits.undo()
        assertEquals("bearbeitet", session.translation?.text)

        edits.clear()
        assertNull(session.translation)
        edits.undo()
        assertEquals("bearbeitet", session.translation?.text)
        edits.redo()
        assertNull(session.translation)
        assertNull(session.text)
        edits.undo()
        assertEquals("bearbeitet", session.translation?.text)
    }

    /** The user agreed to lose their words, so nothing of them can come back into the text that took their place. */
    @Test
    fun anotherTextFromAFileStartsANewHistory() {
        edits.edit("my words")
        state.value = state.value.copy(session = session.withText(read))

        edits.undo()
        assertEquals("read", session.working)

        // Right after the last letter, but the first change of this text: it is a step all the same.
        edits.edit("read!")
        edits.undo()
        assertEquals("read", session.working)
    }

    @Test
    fun nothingIsUndoneOrDoneAgainWhileTheAppWorks() {
        edits.edit("one")
        typeAfterAPause("two")
        edits.undo()
        state.value = state.value.copy(activity = Activity.Translating)

        edits.undo()
        edits.redo()

        assertEquals("one", session.working)
    }
}
