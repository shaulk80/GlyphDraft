package com.glyphdraft.ui.state

/** How many changes Undo can take back; older ones are forgotten, so that a long text does not pile up in memory. */
private const val MAX_STEPS = 100

/**
 * The text and the translation as they were at one moment. [dropsTranslation] marks a step that takes the translation
 * away when it is done again ("Clear").
 */
data class TextStep(
    val text: SessionText?,
    val translated: TranslatedText?,
    val dropsTranslation: Boolean = false,
)

/** What Undo ([past], the latest last) and Redo ([future], the next first) go through. */
data class TextHistory(
    val past: List<TextStep> = emptyList(),
    val future: List<TextStep> = emptyList(),
)

private val WorkSession.now: TextStep get() = TextStep(text, translated)

/** The same, with the text of this moment kept for Undo; called before a change. What was undone is then forgotten. */
fun WorkSession.remembering(): WorkSession = copy(history = TextHistory((history.past + now).takeLast(MAX_STEPS)))

/** The text as it was before the last change, with the origin it had then: what may be sent of it follows the origin. */
fun WorkSession.undone(): WorkSession {
    val step = history.past.lastOrNull() ?: return this
    val left = now.copy(dropsTranslation = translated == null && step.translated != null)
    return goingTo(step, TextHistory(history.past.dropLast(1), listOf(left) + history.future))
}

/** The change that was undone last, again. */
fun WorkSession.redone(): WorkSession {
    val step = history.future.firstOrNull() ?: return this
    return goingTo(step, TextHistory(history.past + now, history.future.drop(1)))
}

/** A translation that was made since then stays; one that was taken away comes back. */
private fun WorkSession.goingTo(step: TextStep, history: TextHistory): WorkSession {
    val shown = if (step.dropsTranslation) null else translated ?: step.translated
    return copy(text = step.text, translated = shown, history = history)
}
