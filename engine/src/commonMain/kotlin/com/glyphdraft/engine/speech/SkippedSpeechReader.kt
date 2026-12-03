package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome

/**
 * Reads a chunk and, when too little came of it, reads it again. The model sometimes decides that it has finished long
 * before the speech has (issue #92), and nothing but the amount of text tells. Such a chunk is also written in the
 * other ways of [Decoding] and in two halves; the longest of these replaces the first reading when it is clearly longer.
 */
internal class SkippedSpeechReader(private val reader: WindowReader) {
    suspend fun read(chunk: SpeechChunk, language: Language?): Outcome<WindowText> {
        val isShort = { text: WindowText -> isShort(text, chunk) }
        val readings =
            when (val read = reader.read(chunk.samples, language, isShort)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> read.value
            }
        val first = readings.first()
        if (!isShort(first)) {
            return Outcome.Success(first)
        }

        val halves =
            when (val read = readHalves(chunk, first.language)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> read.value
            }
        val longest = (readings + listOfNotNull(halves)).maxBy { it.text.length }
        val isClearlyLonger = longest.text.length > first.text.length * CLEARLY_LONGER

        return Outcome.Success(if (isClearlyLonger) longest else first)
    }

    /** Speech, and so few ids for its sounding time that part of it is likely left out. */
    private fun isShort(text: WindowText, chunk: SpeechChunk): Boolean {
        val sounding = chunk.soundingSeconds

        return text.language != null && sounding >= MIN_SOUNDING_SECONDS && text.words < sounding * MIN_WORDS_PER_SECOND
    }

    /** The two halves of the chunk read one after the other as one text; null when there is no pause to cut it in. */
    private suspend fun readHalves(chunk: SpeechChunk, language: Language?): Outcome<WindowText?> {
        val halves = chunk.halves()
        if (halves.isEmpty()) {
            return Outcome.Success(null)
        }

        val transcript = Transcript()
        var words = 0
        for (half in halves) {
            when (val read = reader.read(half, language)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> {
                    val text = read.value.first()
                    transcript.add(text.text, afterPause = false)
                    words += text.words
                }
            }
        }

        return Outcome.Success(WindowText(language, transcript.text, words))
    }

    private companion object {
        /** Whole windows of speech had 2.5 ids a second and more, those with speech left out 1.3 at most. */
        const val MIN_WORDS_PER_SECOND = 2.0

        /** Less sound than this may well be a cough or a noise, which reading again would only turn into words. */
        const val MIN_SOUNDING_SECONDS = 5.0

        const val CLEARLY_LONGER = 1.2
    }
}
