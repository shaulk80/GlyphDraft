package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Translator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The work on [AppState.session]: takes the text from the chosen file and translates it. The [AppController] owns the
 * coroutine and the busy flag, and starts a step only when it may run.
 *
 * Here are the three gates before anything leaves the device, each right before the call: [read] for images, [listen]
 * for audio and [runTranslation] for text. [engine] and [translator] choose between the device and the services.
 */
internal class WorkFlow(
    private val state: MutableStateFlow<AppState>,
    private val engine: OcrEngine,
    private val translator: Translator,
    private val speechFlow: SpeechFlow?,
    private val installFlow: InstallFlow,
    private val keyFlow: ApiKeyFlow,
) {
    /** Reads the chosen image, or writes down the chosen audio, then translates the text when a target is chosen. */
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
        val from = text.result.language
        if (from == target) {
            state.showNotice("The text is already in ${target.displayName}.", isError = false)
            return
        }

        if (state.value.translatesOnline) {
            runTranslation(text, target)
            return
        }

        val missing = installFlow.packsNeededForTranslation(from, target)
        when {
            missing == null ->
                state.showNotice("There is no translation from ${from.displayName} to ${target.displayName}.", isError = true)

            missing.isNotEmpty() -> installFlow.offer(missing, AfterInstall.Translate)
            else -> runTranslation(text, target)
        }
    }

    /** Translates [text] into [target] with models that are installed, or online. */
    suspend fun runTranslation(text: SessionText, target: Language) {
        // The one gate before text can leave the device. Nothing suspends between it and the engine's choice of translator.
        val unasked = state.value.translatorWithoutConsent
        if (unasked != null) {
            state.update { it.copy(translationConsentPrompt = unasked) }
            return
        }

        state.update { it.copy(activity = Activity.Translating, session = it.session.copy(translation = null)) }
        when (val outcome = translator.translate(text.working, text.result.language, target)) {
            is Outcome.Success -> state.update { it.copy(session = it.session.copy(translation = outcome.value)) }
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    private suspend fun read(image: Source.Image) {
        // The one gate before an image can leave the device. Nothing suspends between it and the engine's choice of reader.
        val unasked = state.value.readerWithoutConsent
        if (unasked != null) {
            state.update { it.copy(consentPrompt = unasked) }
            return
        }

        val current = state.value
        val reader = current.nextReader
        when (val outcome = engine.recognize(image.input, current.language, current.settings.correctMistakes)) {
            is Outcome.Success -> accept(SessionText(image, outcome.value, readBy = reader))
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    private suspend fun listen(audio: Source.Audio) {
        val flow = speechFlow ?: return
        // The one gate before audio can leave the device. Nothing suspends between it and the choice of the recognizer.
        val unasked = state.value.recognizerWithoutConsent
        if (unasked != null) {
            state.update { it.copy(recognitionConsentPrompt = unasked) }
            return
        }

        val recognizer = state.value.chosenRecognizer
        when (val outcome = flow.recognize(audio.input)) {
            is Outcome.Success -> heard(SessionText(audio, outcome.value, heardBy = recognizer))
            is Outcome.Failure -> state.showNotice(outcome.message, isError = true)
        }
    }

    /** Audio without speech gives no text, and its language is then a guess, so there is no result to show. */
    private suspend fun heard(text: SessionText) {
        if (text.result.text.isBlank()) {
            state.showNotice("No speech was heard in ${text.source.name}.", isError = false)
            return
        }

        accept(text)
    }

    /** Shows the new [text], then translates it when a target is chosen and the engine trusts what it read. */
    private suspend fun accept(text: SessionText) {
        val doubted = text.result.lowQuality
        // The hint of a doubted reading names a reader that has a key, so the keys are looked up before it shows.
        if (doubted && !state.value.readsOnline && !text.isSpoken) {
            state.value.onlineReaders.forEach { keyFlow.lookUp(it.id) }
        }

        state.update { it.copy(session = it.session.withText(text)).opening(Screen.Result) }
        val target = state.value.target
        if (target != null && !doubted) {
            translate(text, target)
        }
    }
}
