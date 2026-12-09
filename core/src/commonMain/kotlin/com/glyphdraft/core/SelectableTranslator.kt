package com.glyphdraft.core

/**
 * Translates on the device or with the online translator that the user chose. [chosenTranslator] is asked on every call
 * and gives the [OnlineTranslator.id], or null for translation on the device. There is no fallback in either direction,
 * as in [SelectableOcrEngine]: a text goes online only when that is chosen, and a failed online translation is reported
 * as it is. A translation that was sent online says to which service ([Translation.onlineService]).
 */
class SelectableTranslator(
    private val onDevice: Translator,
    /** The engine of each online translator, by its id. */
    private val online: Map<String, Translator>,
    private val chosenTranslator: suspend () -> String?,
) : Translator {
    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        val id = chosenTranslator() ?: return onDevice.translate(text, from, to)
        val engine = online[id] ?: return Outcome.Failure("The online translator \"$id\" is not part of this version.")

        return engine.translate(text, from, to).map { if (from == to) it else it.copy(onlineService = id) }
    }
}
