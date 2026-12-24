package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import kotlin.math.exp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * What one window gave: the [text] in [language], written as [words] ids; the language is null and nothing is written
 * when the model heard no speech.
 */
internal data class WindowText(val language: Language?, val text: String, val words: Int)

/** How a window is written. [PLAIN] is the usual way; the others are for a window of which too little came. */
internal enum class Decoding {
    /** The model is told to write no times. */
    PLAIN,

    /** The model is not told so, and still only words are taken. */
    OPEN,

    /** The model writes times between the words ([TimestampRules]). */
    TIMED,
}

/**
 * Reads one window with Whisper, always taking the most likely next id. Nothing is written when the model itself thinks
 * there is no speech, and writing stops when it goes round in a loop ([RepetitionGuard]).
 */
internal class WindowReader(
    private val network: WhisperNetwork,
    private val vocabulary: WhisperVocabulary,
) {
    private val ids = vocabulary.ids

    /**
     * The window written [Decoding.PLAIN] and, when [again] asks for more after that, in the other ways as well. With
     * [language] null the language is the one of [Language.Supported] that the model finds most likely.
     */
    suspend fun read(
        samples: FloatArray,
        language: Language?,
        again: (WindowText) -> Boolean = { false },
    ): Outcome<List<WindowText>> =
        when (val encoded = network.encode(MelSpectrogram.of(samples))) {
            is Outcome.Failure -> encoded
            is Outcome.Success -> encoded.value.use { readEncoded(it, language, again) }
        }

    private suspend fun readEncoded(
        window: EncodedWindow,
        hint: Language?,
        again: (WindowText) -> Boolean,
    ): Outcome<List<WindowText>> {
        // One step after the start id tells the language and whether there is speech at all.
        val scores =
            when (val first = window.decoder().use { it.next(intArrayOf(ids.start)) }) {
                is Outcome.Failure -> return first
                is Outcome.Success -> first.value
            }
        if (probability(scores, ids.noSpeech) > NO_SPEECH_THRESHOLD) {
            return Outcome.Success(listOf(WindowText(null, "", 0)))
        }

        val language = hint ?: mostLikelyLanguage(scores)
        val languageId =
            ids.languageIds[language.code]
                ?: return Outcome.Failure(ModelProblem.Unusable("the speech model does not know the language ${language.code}"))
        val start = intArrayOf(ids.start, languageId, ids.transcribe)
        val prompts = LanguagePrompts.of(language).map { before(it) + start }

        val plain =
            when (val written = writeMarked(window, language, prompts, Decoding.PLAIN)) {
                is Outcome.Failure -> return written
                is Outcome.Success -> written.value
            }
        val readings = mutableListOf(plain)
        if (again(plain)) {
            for (decoding in listOf(Decoding.TIMED, Decoding.OPEN)) {
                when (val written = writeMarked(window, language, prompts, decoding)) {
                    is Outcome.Failure -> return written
                    is Outcome.Success -> readings.add(written.value)
                }
            }
        }

        return Outcome.Success(readings)
    }

    /**
     * The window written after the first of [prompts], and after the next ones as long as it has an overlong sentence;
     * the best marked of these.
     */
    private suspend fun writeMarked(
        window: EncodedWindow,
        language: Language,
        prompts: List<IntArray>,
        decoding: Decoding,
    ): Outcome<WindowText> {
        var best =
            when (val written = write(window, prompts.first(), decoding)) {
                is Outcome.Failure -> return written
                is Outcome.Success -> textOf(written.value, language)
            }
        for (prompt in prompts.drop(1)) {
            if (!LanguagePrompts.isRunOn(best.text)) {
                break
            }

            val other =
                when (val written = write(window, prompt, decoding)) {
                    is Outcome.Failure -> return written
                    is Outcome.Success -> textOf(written.value, language)
                }
            if (LanguagePrompts.isBetterMarked(other.text, best.text)) {
                best = other
            }
        }

        return Outcome.Success(best)
    }

    private fun textOf(words: List<Int>, language: Language): WindowText =
        WindowText(language, vocabulary.text(words), words.size)

    /** [sentence] as the text that stands before the window; nothing for an empty one. */
    private fun before(sentence: IntArray): IntArray {
        if (sentence.isEmpty()) {
            return sentence
        }

        return intArrayOf(ids.startOfPrevious) + sentence
    }

    private fun mostLikelyLanguage(scores: FloatArray): Language =
        Language.Supported
            .filter { it.code in ids.languageIds }
            .maxByOrNull { scores[ids.languageIds.getValue(it.code)] }
            ?: Language.English

    /** The ids of the words written; the times of [Decoding.TIMED] are not among them. */
    private suspend fun write(window: EncodedWindow, prompt: IntArray, decoding: Decoding): Outcome<List<Int>> {
        val start = if (decoding == Decoding.PLAIN) prompt + ids.noTimestamps else prompt

        return window.decoder().use { write(it, start, timed = decoding == Decoding.TIMED) }
    }

    private suspend fun write(decoder: TokenDecoder, prompt: IntArray, timed: Boolean): Outcome<List<Int>> {
        val written = ArrayList<Int>()
        val words = ArrayList<Int>()
        var input = prompt
        while (written.size < MAX_TOKENS) {
            currentCoroutineContext().ensureActive()
            val scores =
                when (val step = decoder.next(input)) {
                    is Outcome.Failure -> return step
                    is Outcome.Success -> step.value
                }

            val next = pick(scores, written, timed)
            if (next == ids.end) {
                break
            }

            written.add(next)
            if (next < ids.noTimestamps) {
                words.add(next)
                // The words alone: a loop with times in it never repeats itself exactly.
                val surplus = RepetitionGuard.surplus(words)
                if (surplus > 0) {
                    return Outcome.Success(words.dropLast(surplus))
                }
            }
            input = intArrayOf(next)
        }

        return Outcome.Success(words)
    }

    /** The most likely id among those that may be written: no suppressed one, and a time only when [timed]. */
    private fun pick(scores: FloatArray, written: List<Int>, timed: Boolean): Int {
        ids.suppressed.forEach { suppress(scores, it) }
        if (written.isEmpty()) {
            ids.suppressedFirst.forEach { suppress(scores, it) }
        }
        if (timed) {
            TimestampRules.apply(scores, written, ids)
        }

        var best = ids.end
        val limit = if (timed) scores.size else minOf(ids.noTimestamps, scores.size)
        for (id in 0 until limit) {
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

    private companion object {
        /** Above this the window counts as having no speech (the spike saw 0.77 and more on none, 0.54 at most on speech). */
        private const val NO_SPEECH_THRESHOLD = 0.65

        /** Half of the 448 positions of the decoder, as OpenAI's own code allows for one window. */
        private const val MAX_TOKENS = 224
    }
}
