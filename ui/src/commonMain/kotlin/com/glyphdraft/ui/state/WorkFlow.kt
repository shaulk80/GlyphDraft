package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.TranslationProblem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The work on [AppState.session]: takes the text from the chosen file and translates it. The [AppController] owns the
 * coroutine and the busy flag, and starts a step only when it may run.
 *
 * The [steps] do the work, and ask nothing: this class shows on the screen how each of them ended, a question or an offer
 * included. [languageDetector] tells the language of a text that the user typed; without one the user has to choose it.
 */
internal class WorkFlow(
    private val state: MutableStateFlow<AppState>,
    private val steps: WorkSteps,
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
     * Translates [text] into [target]: says so when nothing is to do, offers the missing models, asks for a missing
     * consent. The old translation stays until the new one is there.
     */
    suspend fun translate(text: SessionText, target: Language) {
        val from = languageOf(text)
        if (from == null) {
            state.showProblem(TranslationProblem.LanguageUnclear)
            return
        }

        val result = steps.translate(text.working, from, target, state.value.stepChoices, onStart = { showWorking(Activity.Translating) })
        when (result) {
            is Translated -> state.update { it.copy(session = it.session.withTranslation(result.translation, text)) }
            is AlreadyInTarget -> state.showNotice(Message.AlreadyIn(target))
            is ModelsMissing -> installFlow.offer(result.packs, AfterInstall.Translate)
            is ConsentMissing -> ask(result.request)
            is StepFailed -> state.showProblem(result.problem)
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

    private suspend fun read(image: Source.Image) {
        show(steps.read(image, state.value.stepChoices, onStart = { showWorking(Activity.Recognizing) }), image)
    }

    private suspend fun listen(audio: Source.Audio) {
        val flow = speechFlow ?: return
        val result =
            flow.showingProgress { onProgress ->
                steps.listen(audio, state.value.stepChoices, onStart = { showWorking(Activity.Recognizing) }, onProgress)
            }
        show(result, audio)
    }

    private fun showWorking(step: Activity) {
        state.update { it.working(step) }
    }

    /** Shows how taking the text from [source] ended. */
    private suspend fun show(result: TextResult, source: Source) {
        when (result) {
            is TextTaken -> accept(result.text)
            is NoSpeech -> state.showNotice(Message.NoSpeechIn(source.name))
            is ConsentMissing -> ask(result.request)
            is StepFailed -> state.showProblem(result.problem)
        }
    }

    /** Asks the user whether something may be sent to the service; the step starts again after a yes. */
    private fun ask(request: ConsentRequest) {
        state.update { it.copy(consentPrompt = request) }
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
}
