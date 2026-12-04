package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome

/** A Whisper of twelve words whose network writes what a test tells it to. */
internal object FakeWhisper {
    const val END = 10
    const val START = 11
    const val TRANSCRIBE = 12
    const val NO_TIMESTAMPS = 20
    const val NO_SPEECH = 13
    const val ENGLISH = 14
    const val HEBREW = 15

    /** A language the model knows and the app does not offer. */
    const val ARMENIAN = 16
    const val CHINESE = 17
    const val START_OF_PREVIOUS = 18
    const val JAPANESE = 19
    private const val SIZE = 24

    const val HELLO = 0
    const val WORLD = 1
    const val AGAIN = 2

    /** Suppressed always, and as the first id. */
    const val NEVER = 3
    const val NOT_FIRST = 4

    /** "。" */
    const val STOP = 5

    /** Words that are longer than a sentence is expected to be, and a short stretch of them. */
    const val LONG = 6
    const val SOME = 7

    val vocabulary =
        WhisperVocabulary(
            WhisperIds(
                start = START,
                end = END,
                transcribe = TRANSCRIBE,
                noTimestamps = NO_TIMESTAMPS,
                noSpeech = NO_SPEECH,
                startOfPrevious = START_OF_PREVIOUS,
                languageIds = mapOf("en" to ENGLISH, "he" to HEBREW, "hy" to ARMENIAN, "zh" to CHINESE, "ja" to JAPANESE),
                suppressed = intArrayOf(NEVER),
                suppressedFirst = intArrayOf(NOT_FIRST),
            ),
            mapOf(
                HELLO to "Hello",
                WORLD to "Ġworld",
                AGAIN to "Ġagain",
                NEVER to "Ġnever",
                NOT_FIRST to "Ġfirst",
                // The three bytes of "。" as the byte-level vocabulary writes them.
                STOP to "ãĢĤ",
                LONG to "a".repeat(50),
                SOME to "b".repeat(20),
            ),
        )

    /** What the model hears in one window. */
    class Heard(
        val written: List<Int> = emptyList(),
        val noSpeech: Boolean = false,
        val language: Int = ENGLISH,
        /** Written when the model is not told to write no times. */
        val again: List<Int> = written,
        /** Written after the punctuated Chinese sentence. */
        val marked: List<Int> = written,
    )

    /** Gives the windows of [heard] in order; the last stays for any further ones. Records what it was asked. */
    class Network(private vararg val heard: Heard) : WhisperNetwork {
        val prompts = ArrayList<List<Int>>()
        var windows = 0
            private set
        var open = 0
            private set
        var failure: Outcome.Failure? = null

        override fun encode(features: FloatArray): Outcome<EncodedWindow> {
            failure?.let { return it }
            val window = heard[minOf(windows, heard.size - 1)]
            windows++
            open++

            return Outcome.Success(Window(window))
        }

        private inner class Window(private val heard: Heard) : EncodedWindow {
            override fun decoder(): TokenDecoder {
                open++
                return Decoder(heard)
            }

            override fun close() {
                open--
            }
        }

        private inner class Decoder(private val heard: Heard) : TokenDecoder {
            private var step = -1
            private var written = heard.written

            override fun next(ids: IntArray): Outcome<FloatArray> {
                if (step < 0) {
                    if (ids.size > 1) {
                        prompts.add(ids.toList())
                        written = writtenAfter(ids)
                    } else {
                        return Outcome.Success(firstStep())
                    }
                }
                step++
                val scores = FloatArray(SIZE)
                // What a careless loop would take: suppressed words and a time score higher than the text.
                scores[NEVER] = 9f
                scores[NO_TIMESTAMPS + 1] = 9f
                if (step == 0) {
                    scores[NOT_FIRST] = 9f
                }
                scores[written.getOrElse(step) { END }] = 5f

                return Outcome.Success(scores)
            }

            private fun writtenAfter(prompt: IntArray): List<Int> {
                val punctuated = listOf(START_OF_PREVIOUS) + LanguagePrompts.PUNCTUATED_CHINESE.toList()
                if (prompt.toList().take(punctuated.size) == punctuated) {
                    return heard.marked
                }

                return if (prompt.last() == NO_TIMESTAMPS) heard.written else heard.again
            }

            private fun firstStep(): FloatArray {
                val scores = FloatArray(SIZE)
                scores[NO_SPEECH] = if (heard.noSpeech) 20f else -20f
                scores[ARMENIAN] = 8f
                scores[heard.language] = if (heard.language == ARMENIAN) 8f else 6f
                // Hebrew is second best when the model takes the window for Armenian.
                if (heard.language == ARMENIAN) {
                    scores[HEBREW] = 7f
                }

                return scores
            }

            override fun close() {
                open--
            }
        }
    }

    fun promptFor(language: Language): List<Int> =
        listOf(START, vocabulary.ids.languageIds.getValue(language.code), TRANSCRIBE, NO_TIMESTAMPS)
}
