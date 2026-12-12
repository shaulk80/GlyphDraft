package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Translation
import com.glyphdraft.core.Translator
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The online [Translator] of [OnlineTranslatorList.Anthropic]: sends the text to the Claude API with the user's own key
 * (decision 0045). One translator asks one [model]. Every pair of the eight languages is one direct request, so [Translation.route] is `[from, to]`. A long
 * text goes in parts ([TranslationChunks]), one request each, in order; the first failure ends the translation, because
 * a text with a part missing is worse than a message. A part whose answer does not keep the lines is asked once more.
 *
 * Whether the user agreed to send text is decided by the caller, at one gate before the call (M7 task 5); this class
 * sends what it is given.
 */
class AnthropicTranslator(
    keys: ApiKeyStore,
    baseUrl: String = ClaudeClient.BASE_URL,
    private val model: OnlineModel = OnlineTranslatorList.Anthropic.models.default,
) : Translator {
    private val provider = OnlineTranslatorList.Anthropic
    private val client = ClaudeClient(keys, provider.id, baseUrl, subject = "online translator")

    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        if (from == to) {
            return Outcome.Success(Translation(text, from, to, listOf(from)))
        }
        if (text.isBlank()) {
            return Outcome.Failure(NO_TEXT)
        }

        return withContext(Dispatchers.Default) { translateParts(text, from, to) }
    }

    private suspend fun translateParts(text: String, from: Language, to: Language): Outcome<Translation> {
        val parts = TranslationChunks.split(text, from)
        val translated = ArrayList<String>()
        val answeredBy = LinkedHashSet<String>()
        for ((index, part) in parts.withIndex()) {
            when (val outcome = translatePart(part.text, from, to)) {
                is Outcome.Failure -> return Outcome.Failure(whichPart(outcome.message, index, parts.size), outcome.cause)
                is Outcome.Success -> {
                    translated.add(outcome.value.text)
                    answeredBy.add(ClaudeModels.nameOfAnswer(outcome.value.model, model))
                }
            }
        }

        return Outcome.Success(
            Translation(TranslationChunks.join(parts, translated, to), from, to, listOf(from, to), onlineModels = answeredBy.toList()),
        )
    }

    /** The answer is asked for again once when its lines do not match; any other failure is final at once. */
    private suspend fun translatePart(part: String, from: Language, to: Language): Outcome<ClaudeAnswer> {
        val marked = MarkedText(part)
        var outcome = ask(marked, from, to)
        if (outcome is Outcome.Failure && outcome.message == MarkedText.WRONG_MARKERS) {
            outcome = ask(marked, from, to)
        }

        return outcome
    }

    /** The translated lines of one part and the model that answered with them. */
    private suspend fun ask(marked: MarkedText, from: Language, to: Language): Outcome<ClaudeAnswer> =
        client.send(MISSING_KEY) { Outcome.Success(ClaudeTranslation.request(model, from, to, marked.marked)) }
            .flatMap(ClaudeTranslation::answerOf)
            .flatMap { answer -> marked.translated(answer.text).map { ClaudeAnswer(it, answer.model) } }

    private fun whichPart(message: String, index: Int, count: Int): String =
        if (count == 1) message else "$message (part ${index + 1} of $count)"

    companion object {
        const val NO_TEXT = "There is no text to translate."

        private const val MISSING_KEY = "Enter your Anthropic API key to translate online."
    }
}
