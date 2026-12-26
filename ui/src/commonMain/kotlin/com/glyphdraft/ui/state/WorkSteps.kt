package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.SelectableOcrEngine
import com.glyphdraft.core.SelectableSpeechRecognizer
import com.glyphdraft.core.SelectableTranslator
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.core.Translator

/**
 * The steps of the work on one file: read an image, listen to audio, translate a text. Each gives back how it ended and
 * changes nothing on any screen, so that whoever calls it decides what becomes of the result.
 *
 * Here are the three gates before anything leaves the device, one in each step, right before the call. The gate and the
 * engine go by the same [StepChoices], so that what was agreed to is what happens. `onStart` is called once the gate is
 * passed and the engine starts; a step that does not get there never calls it.
 */
internal class WorkSteps(
    private val reader: OcrEngine,
    online: OnlineReading,
    private val translator: Translator,
    onlineTranslation: OnlineTranslation,
    private val speech: SpeechInput?,
    private val catalog: ModelCatalog,
) {
    private val onlineReaders = online.engines
    private val onlineTranslators = onlineTranslation.engines
    private val onlineRecognizers = speech?.online?.engines.orEmpty()

    suspend fun read(image: Source.Image, choices: StepChoices, onStart: () -> Unit = {}): TextResult {
        val request = choices.consentMissingFor(OnlineStep.Reading)
        if (request != null) {
            return ConsentMissing(request)
        }

        onStart()
        val engine = SelectableOcrEngine(reader, onlineReaders) { choices.reading }
        return when (val outcome = engine.recognize(image.input, choices.language, choices.settings.correctMistakes)) {
            is Outcome.Success -> TextTaken(ReadText(image, outcome.value, readBy = choices.reader))
            is Outcome.Failure -> StepFailed(outcome.problem)
        }
    }

    /** [onProgress] may be called from any thread, and still after the call was cancelled. */
    suspend fun listen(
        audio: Source.Audio,
        choices: StepChoices,
        onStart: () -> Unit = {},
        onProgress: (SpeechProgress) -> Unit = {},
    ): TextResult {
        if (speech == null) {
            return StepFailed(Problem.Other("This app takes no audio"))
        }

        val request = choices.consentMissingFor(OnlineStep.Speech)
        if (request != null) {
            return ConsentMissing(request)
        }

        onStart()
        val engine = SelectableSpeechRecognizer(speech.recognizer, onlineRecognizers) { choices.recognizer?.id }
        return when (val outcome = engine.recognize(audio.input, choices.language, choices.settings.speechModel, onProgress)) {
            is Outcome.Success -> heard(ReadText(audio, outcome.value, heardBy = choices.recognizer))
            is Outcome.Failure -> StepFailed(outcome.problem)
        }
    }

    private fun heard(text: ReadText): TextResult = if (text.result.text.isBlank()) NoSpeech else TextTaken(text)

    /**
     * Translates [text] from [from] into [target], which on the device needs the models of the route. An online translator
     * takes every pair and needs no models.
     */
    suspend fun translate(
        text: String,
        from: Language,
        target: Language,
        choices: StepChoices,
        onStart: () -> Unit = {},
    ): TranslationResult =
        if (from == target) {
            AlreadyInTarget
        } else {
            obstacleOnDevice(from, target, choices) ?: runTranslation(text, from, target, choices, onStart)
        }

    /** Why the device cannot translate the pair now; null when it can, or when a service does it. */
    private fun obstacleOnDevice(from: Language, target: Language, choices: StepChoices): TranslationResult? {
        if (choices.translator != null) {
            return null
        }

        val missing = catalog.packsNeededForTranslation(from, target)
        return when {
            missing == null -> StepFailed(TranslationProblem.NoRoute(from, target))
            missing.isNotEmpty() -> ModelsMissing(missing)
            else -> null
        }
    }

    private suspend fun runTranslation(
        text: String,
        from: Language,
        target: Language,
        choices: StepChoices,
        onStart: () -> Unit,
    ): TranslationResult {
        val request = choices.consentMissingFor(OnlineStep.Translation)
        if (request != null) {
            return ConsentMissing(request)
        }

        onStart()
        val engine = SelectableTranslator(translator, onlineTranslators) { choices.translating }
        return when (val outcome = engine.translate(text, from, target)) {
            is Outcome.Success -> Translated(outcome.value)
            is Outcome.Failure -> StepFailed(outcome.problem)
        }
    }
}
