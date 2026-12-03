package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.FakeWhisper.AGAIN
import com.glyphdraft.engine.speech.FakeWhisper.HELLO
import com.glyphdraft.engine.speech.FakeWhisper.Heard
import com.glyphdraft.engine.speech.FakeWhisper.WORLD
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

class SkippedSpeechReaderTest {
    private class Case(
        val name: String,
        val heard: List<Heard>,
        val audio: FloatArray,
        val text: String,
        /** How often the window and its parts were written. */
        val writings: Int,
    )

    private val longer = listOf(HELLO, WORLD, AGAIN)

    @Test
    fun aChunkOfWhichLittleCameIsReadAgain() =
        runTest {
            val cases =
                listOf(
                    Case("a retry wrote more", listOf(Heard(listOf(HELLO), again = longer)), loud(10), "Hello world again", 3),
                    Case("no retry wrote clearly more", listOf(Heard(listOf(HELLO), again = listOf(HELLO))), loud(10), "Hello", 3),
                    Case(
                        "the halves wrote the most",
                        listOf(Heard(listOf(HELLO)), Heard(listOf(HELLO, WORLD)), Heard(listOf(HELLO, AGAIN))),
                        withPause(),
                        "Hello world Hello again",
                        5,
                    ),
                    Case("enough words for the sound", listOf(Heard(tenWords, again = longer)), loud(5), text(tenWords), 1),
                    Case("too little sound to judge", listOf(Heard(listOf(HELLO), again = longer)), loud(4), "Hello", 1),
                    Case("no speech", listOf(Heard(listOf(HELLO), noSpeech = true, again = longer)), loud(10), "", 0),
                )

            for (case in cases) {
                val network = FakeWhisper.Network(*case.heard.toTypedArray())

                val read = SkippedSpeechReader(WindowReader(network, FakeWhisper.vocabulary)).read(chunk(case.audio), Language.English)

                assertEquals(case.text, assertIs<Outcome.Success<WindowText>>(read, case.name).value.text, case.name)
                assertEquals(case.writings, network.prompts.size, case.name)
                assertEquals(0, network.open, "${case.name}: something was left open")
            }
        }

    /** Ten ids that are no loop. */
    private val tenWords = listOf(HELLO, WORLD, AGAIN, WORLD, HELLO, AGAIN, HELLO, WORLD, HELLO, AGAIN)

    private fun text(ids: List<Int>): String = FakeWhisper.vocabulary.text(ids)

    private fun chunk(audio: FloatArray): SpeechChunk {
        val segmenter = SpeechSegmenter()
        val chunks = segmenter.add(audio) + segmenter.finish()

        return chunks.single()
    }

    private fun withPause(): FloatArray = Signals.join(listOf(loud(5), FloatArray(AudioSamples.SAMPLE_RATE / 2), loud(5)))

    private fun loud(length: Int): FloatArray = Signals.tone(AudioSamples.SAMPLE_RATE, 300.0, length * AudioSamples.SAMPLE_RATE)
}
