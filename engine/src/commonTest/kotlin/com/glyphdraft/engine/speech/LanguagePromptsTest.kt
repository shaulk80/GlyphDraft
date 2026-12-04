package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.FakeWhisper.HELLO
import com.glyphdraft.engine.speech.FakeWhisper.Heard
import com.glyphdraft.engine.speech.FakeWhisper.LONG
import com.glyphdraft.engine.speech.FakeWhisper.SOME
import com.glyphdraft.engine.speech.FakeWhisper.STOP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

/** Which sentence a window is written after, and when it is written again for want of punctuation (#96). */
class LanguagePromptsTest {
    private class Case(
        val name: String,
        val written: List<Int>,
        val marked: List<Int>,
        val kept: List<Int>,
        val writings: Int,
    )

    @Test
    fun aChineseWindowWithAnOverlongSentenceIsWrittenAgain() =
        runTest {
            val runOn = listOf(LONG, SOME)
            val cases =
                listOf(
                    Case("the second writing has marks", runOn, listOf(LONG, STOP, SOME), listOf(LONG, STOP, SOME), 2),
                    Case("a short text", listOf(SOME), listOf(HELLO), listOf(SOME), 1),
                    Case("marks cut it short enough", listOf(SOME, STOP, SOME, STOP, SOME), listOf(HELLO), listOf(SOME, STOP, SOME, STOP, SOME), 1),
                    Case("the second writing is no better", runOn, listOf(SOME, LONG), runOn, 2),
                    Case("the second writing left much out", runOn, listOf(SOME, STOP, HELLO), runOn, 2),
                )

            for (case in cases) {
                val network = FakeWhisper.Network(Heard(case.written, marked = case.marked))

                val text = read(network, Language.Chinese)

                assertEquals(FakeWhisper.vocabulary.text(case.kept), text, case.name)
                assertEquals(case.writings, network.prompts.size, case.name)
                assertEquals(0, network.open, "${case.name}: something was left open")
            }
        }

    @Test
    fun japaneseIsAskedForWithPunctuationAndOnce() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(LONG, SOME)))

            read(network, Language.Japanese)

            val before = listOf(FakeWhisper.START_OF_PREVIOUS) + LanguagePrompts.PUNCTUATED_JAPANESE.toList()
            assertEquals(listOf(before + FakeWhisper.promptFor(Language.Japanese)), network.prompts)
        }

    @Test
    fun otherLanguagesAreNotWrittenAgainForALongSentence() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(LONG, SOME)))

            read(network, Language.English)

            assertEquals(listOf(FakeWhisper.promptFor(Language.English)), network.prompts)
        }

    private suspend fun read(network: FakeWhisper.Network, language: Language): String {
        val samples = FloatArray(AudioSamples.SAMPLE_RATE)
        val outcome = WindowReader(network, FakeWhisper.vocabulary).read(samples, language)

        return assertIs<Outcome.Success<List<WindowText>>>(outcome).value.single().text
    }
}
