package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Translator
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The work on [AppState.session]: takes the text from the chosen file and translates it. The [AppController] owns the
 * coroutine and the busy flag, and starts a step only when it may run.
 *
 * Here are the three gates before anything leaves the device, each right before the call: [read] for images, [listen]
 * for audio and [runTranslation] for text. [engine] and [translator] choose between the device and the services.
 * [languageDetector] tells the language of a text that the user typed; without one the user has to choose it.
 */
internal class WorkFlow(
    private val state: MutableStateFlow<AppState>,
    private val engine: OcrEngine,
    private val translator: Translator,
    private val speechFlow: SpeechFlow?,
    private val installFlow: InstallFlow,
    private val keyFlow: ApiKeyFlow,
    private val languageDetector: LanguageDetector?,
) {
    /** Reads the chosen image, or writes down the chosen audio, then translates the text when that was asked for. */
    suspend fun recognize() {
        when (val source = state.value.session.source) {
            is Source.Image -> read(source)
            is Source.Audio -> listen(source)
            null -> Unit
        }
    }

    /** Reads [image] with [reader], though the settings may say otherwise; they stay as they are. */
    suspend fun readOnce(reader: OnlineReader, image: Source.Image) {
        state.update { it.copy(onceReader = reader) }
        try {
            read(image)
        } finally {
            // While the consent is asked, the answer still has to find that this was a one-time reading.
            state.update { if (it.consentPrompt == null) it.copy(onceReader = null) else it }
        }
    }

    /**
     * Translates [text] into [target]: says so when nothing is to do, offers the missing models, else runs the route.
     * An online translator takes every pair and needs no models.
     */
    suspend fun translate(text: SessionText, target: Language) {
        val from = languageOf(text)
        if (from == null) {
            state.showNotice(UNKNOWN_LANGUAGE, isError = true)
            return
        }

        if (from == target) {
            state.showNotice("The text is already in ${target.displayName}.", isError = false)
            return
        }

        if (state.value.translatesOnline) {
            runTranslation(text, from, target)
            return
        }

        val missing = installFlow.packsNeededForTranslation(from, target)
        when {
            missing == null ->
                state.showNotice("There is no translation from ${from.displayName} to ${target.displayName}.", isError = true)

            missing.isNotEmpty() -> installFlow.offer(missing, AfterInstall.Translate)
            else -> runTranslation(text, from, target)
        }
    }

    /** The language of [text]; that of the user's own text is the chosen one, else it is detected. Null when it is not clear. */
    private suspend fun languageOf(text: SessionText): Language? =
        when (text) {
            is ReadText -> text.result.language
            is TypedText -> state.value.language ?: detect(text)
        }

    private suspend fun detect(text: TypedText): Language? {
        val detected = languageDetector?.detect(text.working, state.value.languages.toSet())?.language
        // Cancel frees the screen at once, so the user may have typed on by now.
        currentCoroutineContext().ensureActive()
        state.update { it.copy(session = it.session.copy(text = text.copy(detected = detected))) }
        return detected
    }

    /** Translates [text] into [target] with models that are installed, or online. The old translation stays until then. */
    private suspend fun runTranslation(text: SessionText, from: Language, target: Language) {
        // The one gate before text can leave the device. Nothing suspends between it and the engine's choice of translator.
        if (asksConsentFor(OnlineStep.Translation)) {
            return
        }

        state.update { it.working(Activity.Translating) }
        when (val outcome = translator.translate(text.working, from, target)) {
            is Outcome.Success -> state.update { it.copy(session = it.session.withTranslation(outcome.value, text)) }
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    /** Asks the user when [step] would send something to a service that they have not agreed to; then nothing may be sent. */
    private fun asksConsentFor(step: OnlineStep): Boolean {
        val request = state.value.consentMissingFor(step) ?: return false
        state.update { it.copy(consentPrompt = request) }
        return true
    }

    private suspend fun read(image: Source.Image) {
        // The one gate before an image can leave the device. Nothing suspends between it and the engine's choice of reader.
        if (asksConsentFor(OnlineStep.Reading)) {
            return
        }

        state.update { it.working(Activity.Recognizing) }
        val current = state.value
        val reader = current.nextReader
        when (val outcome = engine.recognize(image.input, current.language, current.settings.correctMistakes)) {
            is Outcome.Success -> accept(ReadText(image, outcome.value, readBy = reader))
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    private suspend fun listen(audio: Source.Audio) {
        val flow = speechFlow ?: return
        // The one gate before audio can leave the device. Nothing suspends between it and the choice of the recognizer.
        if (asksConsentFor(OnlineStep.Speech)) {
            return
        }

        state.update { it.working(Activity.Recognizing) }
        val recognizer = state.value.chosenRecognizer
        when (val outcome = flow.recognize(audio.input)) {
            is Outcome.Success -> heard(ReadText(audio, outcome.value, heardBy = recognizer))
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    /** Audio without speech gives no text, and its language is then a guess, so there is no result to show. */
    private suspend fun heard(text: ReadText) {
        if (text.result.text.isBlank()) {
            state.showNotice("No speech was heard in ${text.source.name}.", isError = false)
            return
        }

        accept(text)
    }

    /** Shows the new [text], then translates it when that was asked for and the engine trusts what it read. */
    private suspend fun accept(text: ReadText) {
        // The screen is free as soon as the user cancels, so a text that comes after that could overwrite what they typed.
        currentCoroutineContext().ensureActive()
        val doubted = text.result.lowQuality
        // The hint of a doubted reading names a reader that has a key, so the keys are looked up before it shows.
        if (doubted && !state.value.readsOnline && !text.isSpoken) {
            state.value.onlineReaders.forEach { keyFlow.lookUp(it.id) }
        }

        state.update { it.copy(session = it.session.withText(text)) }
        val target = state.value.target
        if (state.value.translatesAfter && target != null && !doubted) {
            translate(text, target)
        }
    }

    private companion object {
        const val UNKNOWN_LANGUAGE = "The language of the text is not clear. Choose it, then translate again."
    }
}
