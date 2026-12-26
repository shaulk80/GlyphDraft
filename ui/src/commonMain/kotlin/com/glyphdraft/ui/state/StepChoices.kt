package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineChoice
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Settings

/**
 * What the user chose for the steps of [WorkSteps], as it was at one moment: a change that comes later counts for the
 * next step, not for the one that runs. A step without a service ([reader], [recognizer], [translator]) is done on the
 * device. [language] is that of the file; null means "detect it".
 */
internal data class StepChoices(
    val settings: Settings = Settings(),
    val language: Language? = null,
    val reader: OnlineReader? = null,
    val recognizer: OnlineRecognizer? = null,
    val translator: OnlineTranslator? = null,
) {
    /** What an image goes online with; null when it is read on the device. */
    val reading: OnlineChoice? get() = reader?.let { OnlineChoice(it.id, settings.readingModel) }

    /** What a text goes online with to be translated; null when it is translated on the device. */
    val translating: OnlineChoice? get() = translator?.let { OnlineChoice(it.id, settings.translationModel) }

    /** What to ask before [step] runs; null when nothing leaves the device in it, or when the user agreed already. */
    fun consentMissingFor(step: OnlineStep): ConsentRequest? =
        serviceOf(step)?.takeIf { it.id !in settings.serviceConsents }?.let { ConsentRequest(it, step) }

    /** The service that [step] sends to; null when it is done on the device. */
    private fun serviceOf(step: OnlineStep): OnlineService? =
        when (step) {
            OnlineStep.Reading -> reader?.let { OnlineService(it.id, it.name) }
            OnlineStep.Speech -> recognizer?.let { OnlineService(it.id, it.name) }
            OnlineStep.Translation -> translator?.let { OnlineService(it.id, it.name) }
        }
}

/** The choices for the next step in the studio. */
internal val AppState.stepChoices: StepChoices
    get() = StepChoices(settings, language, nextReader, chosenRecognizer, chosenTranslator)
