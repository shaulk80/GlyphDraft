package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.Translation
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.core.Translator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A [Translator] that asks an online [service] (decision 0045). Every pair of the eight languages is one direct request,
 * so [Translation.route] is `[from, to]`. A long text goes in parts ([TranslationChunks]), one request each, in order;
 * the first failure ends the translation, because a text with a part missing is worse than a message. A part whose answer
 * does not keep the lines is asked once more.
 *
 * Whether the user agreed to send text is decided by the caller, at one gate before the call (M7 task 5); this class
 * sends what it is given.
 */
internal class OnlineTextTranslator(
    private val service: TranslatingService,
) : Translator {
    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        if (from == to) {
            return Outcome.Success(Translation(text, from, to, listOf(from)))
        }
        if (text.isBlank()) {
            return Outcome.Failure(TranslationProblem.NothingToTranslate)
        }

        return withContext(Dispatchers.Default) { translateParts(text, from, to) }
    }

    private suspend fun translateParts(text: String, from: Language, to: Language): Outcome<Translation> {
        val parts = TranslationChunks.split(text, from)
        val translated = ArrayList<String>()
        val answeredBy = LinkedHashSet<String>()
        for ((index, part) in parts.withIndex()) {
            when (val outcome = translatePart(part.text, from, to)) {
                is Outcome.Failure -> return Outcome.Failure(whichPart(outcome.problem, index, parts.size), outcome.cause)
                is Outcome.Success -> {
                    translated.add(outcome.value.text)
                    answeredBy.add(outcome.value.modelName)
                }
            }
        }

        return Outcome.Success(
            Translation(TranslationChunks.join(parts, translated, to), from, to, listOf(from, to), onlineModels = answeredBy.toList()),
        )
    }

    /** The answer is asked for again once when its lines do not match; any other failure is final at once. */
    private suspend fun translatePart(part: String, from: Language, to: Language): Outcome<TranslatedPart> {
        val marked = MarkedText(part)
        val prompt = TranslationPrompts.prompt(from, to, marked.marked)
        repeat(ASKS) {
            val answer =
                when (val asked = service.ask(prompt)) {
                    is Outcome.Failure -> return asked
                    is Outcome.Success -> asked.value
                }
            val lines = marked.translated(answer.text)
            if (lines != null) {
                return Outcome.Success(TranslatedPart(lines, answer.modelName))
            }
        }

        return Outcome.Failure(OnlineProblem.LinesNotKept(service.vendor))
    }

    private fun whichPart(problem: Problem, index: Int, count: Int): Problem =
        if (count == 1) problem else OnlineProblem.InPart(problem, index + 1, count)

    /** The translated lines of one part, blank lines at its ends included, and the model that wrote them. */
    private class TranslatedPart(
        val text: String,
        val modelName: String,
    )

    private companion object {
        const val ASKS = 2
    }
}
