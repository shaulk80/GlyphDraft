package com.glyphdraft.ui.state

import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Translation
import com.glyphdraft.core.isInstalled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** What only the [AppController] can do for the batch, because it holds the jobs and the settings. */
internal interface BatchHelp {
    /** Waits until a step that was cancelled in the studio has let go of its engine. */
    suspend fun awaitEngine()

    fun agreeTo(serviceId: String)

    /** Opens the page of the API keys and says that the one of [service] is needed. */
    fun askForKey(service: OnlineService)

    /** Starts the download of [packs], which the user agreed to, in its dialog. */
    fun startDownload(packs: List<ModelPack>)
}

/** The app around the batch, as the batch sees it: the screens, the settings and the downloads that both share. */
internal class BatchStudio(
    private val state: MutableStateFlow<AppState>,
    private val catalog: ModelCatalog,
    private val keyFlow: ApiKeyFlow,
    private val help: BatchHelp,
) : BatchHelp by help {
    fun tell(message: Message) = state.showNotice(message)

    fun setBatchRuns(runs: Boolean) {
        state.update { it.copy(batchRuns = runs) }
    }

    fun showBatch() {
        state.update { if (it.screen == Screen.Home) it.opening(Screen.Batch).copy(notice = null) else it }
    }

    fun showStudio() {
        state.update { if (it.showsBatch) it.copy(backStack = listOf(Screen.Home), notice = null) else it }
    }

    /** Shows [text] and its [translation] in the studio, as if it was taken there. */
    fun show(text: ReadText, translation: Translation?) {
        val shown = state.value.session.withSource(text.source).withText(text).copy(translated = null)
        val session = translation?.let { shown.withTranslation(it, text) } ?: shown
        state.update { it.copy(session = session, translatesAfter = it.target != null) }
        showStudio()
    }

    /** False when the key has to be entered first. */
    suspend fun hasKeyFor(service: OnlineService): Boolean {
        keyFlow.lookUp(service.id)
        val stored = state.value.keys[service.id] == KeyStatus.Stored
        if (!stored) {
            help.askForKey(service)
        }
        return stored
    }

    /** Downloads [packs]; true when all of them are installed. The user can cancel, and repeat what failed. */
    suspend fun download(packs: List<ModelPack>): Boolean {
        if (packs.isNotEmpty()) {
            help.startDownload(packs)
            state.first { it.installPrompt == null && !it.busy }
        }

        return packs.all(catalog::isInstalled)
    }
}
