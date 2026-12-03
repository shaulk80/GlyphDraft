package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import kotlin.math.exp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** What one window gave: the [text] in [language]; both are empty or null when the model heard no speech. */
internal data class WindowText(val language: Language?, val text: String)

/**
 * Reads one window with Whisper, always taking the most likely next id (no timestamps). Nothing is written when the
 * model itself thinks there is no speech, and writing stops when it goes round in a loop ([RepetitionGuard]).
 */
internal class WindowReader(
    private val network: WhisperNetwork,
    private val vocabulary: WhisperVocabulary,
) {
    private val ids = vocabulary.ids

    /** With [language] null the language is the one of [Language.Supported] that the model finds most likely. */
    suspend fun read(samples: FloatArray, language: Language?): Outcome<WindowText> =
        when (val encoded = network.encode(MelSpectrogram.of(samples))) {
            is Outcome.Failure -> encoded
            is Outcome.Success -> encoded.value.use { readEncoded(it, language) }
        }

    private suspend fun readEncoded(window: EncodedWindow, hint: Language?): Outcome<WindowText> {
        // One step after the start id tells the language and whether there is speech at all.
        val scores =
            when (val first = window.decoder().use { it.next(intArrayOf(ids.start)) }) {
                is Outcome.Failure -> return first
                is Outcome.Success -> first.value
            }
        if (probability(scores, ids.noSpeech) > NO_SPEECH_THRESHOLD) {
            return Outcome.Success(WindowText(null, ""))
        }

        val language = hint ?: mostLikelyLanguage(scores)
        val languageId =
            ids.languageIds[language.code]
                ?: return Outcome.Failure("The speech model does not know ${language.displayName}.")
        val prompt = before(language) + intArrayOf(ids.start, languageId, ids.transcribe, ids.noTimestamps)

        return window.decoder().use { write(it, prompt) }.map { WindowText(language, vocabulary.text(it)) }
    }

    /**
     * What is put before the start id. Left to itself, the model writes Chinese in traditional characters as often as
     * not (and base without punctuation); a sentence in simplified characters before the window settles both.
     */
    private fun before(language: Language): IntArray {
        if (language != Language.Chinese) {
            return IntArray(0)
        }

        return intArrayOf(ids.startOfPrevious) + SIMPLIFIED_CHINESE
    }

    private fun mostLikelyLanguage(scores: FloatArray): Language =
        Language.Supported
            .filter { it.code in ids.languageIds }
            .maxByOrNull { scores[ids.languageIds.getValue(it.code)] }
            ?: Language.English

    private suspend fun write(decoder: TokenDecoder, prompt: IntArray): Outcome<List<Int>> {
        val written = ArrayList<Int>()
        var input = prompt
        while (written.size < MAX_TOKENS) {
            currentCoroutineContext().ensureActive()
            val scores =
                when (val step = decoder.next(input)) {
                    is Outcome.Failure -> return step
                    is Outcome.Success -> step.value
                }

            val next = pick(scores, isFirst = written.isEmpty())
            if (next == ids.end) {
                break
            }

            written.add(next)
            val surplus = RepetitionGuard.surplus(written)
            if (surplus > 0) {
                return Outcome.Success(written.dropLast(surplus))
            }
            input = intArrayOf(next)
        }

        return Outcome.Success(written)
    }

    /** The most likely id among those that may be written: no suppressed one, and nothing about time. */
    private fun pick(scores: FloatArray, isFirst: Boolean): Int {
        ids.suppressed.forEach { suppress(scores, it) }
        if (isFirst) {
            ids.suppressedFirst.forEach { suppress(scores, it) }
        }

        var best = ids.end
        for (id in 0 until minOf(ids.noTimestamps, scores.size)) {
            if (scores[id] > scores[best]) {
                best = id
            }
        }

        return best
    }

    private fun suppress(scores: FloatArray, id: Int) {
        if (id in scores.indices) {
            scores[id] = Float.NEGATIVE_INFINITY
        }
    }

    private fun probability(scores: FloatArray, id: Int): Double {
        var highest = Float.NEGATIVE_INFINITY
        for (score in scores) {
            highest = maxOf(highest, score)
        }

        var total = 0.0
        for (score in scores) {
            total += exp((score - highest).toDouble())
        }

        return exp((scores[id] - highest).toDouble()) / total
    }

    companion object {
        /** The ids of "以下是简体中文的句子。" ("what follows are sentences in simplified Chinese"). */
        val SIMPLIFIED_CHINESE = intArrayOf(3588, 4438, 1541, 11249, 222, 29485, 5975, 17174, 1546, 34592, 7626, 1543)

        /** Above this the window counts as having no speech (the spike saw 0.77 and more on none, 0.54 at most on speech). */
        private const val NO_SPEECH_THRESHOLD = 0.65

        /** Half of the 448 positions of the decoder, as OpenAI's own code allows for one window. */
        private const val MAX_TOKENS = 224
    }
}
