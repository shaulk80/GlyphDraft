package com.glyphdraft.ui.state

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Translation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The app around the batch, as the batch sees it: the screens, the settings and the downloads that both share. */
internal class BatchStudio(
    private val state: MutableStateFlow<AppState>,
    private val preparation: Preparation,
) : StudioHelp by preparation {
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
    suspend fun show(text: ReadText, translation: Translation?) {
        val shown = state.value.session.withSource(text.source).withText(text).copy(translated = null)
        val session = translation?.let { shown.withTranslation(it, text) } ?: shown
        state.update { it.copy(session = session, translatesAfter = it.target != null) }
        showStudio()
        dropReplacedRecording()
    }

    /** False when the key has to be entered first. */
    suspend fun hasKeyFor(service: OnlineService): Boolean = preparation.hasKeyFor(service, Message.KeyNeededForBatch(service.name))

    /** Downloads [packs]; true when all of them are installed. */
    suspend fun download(packs: List<ModelPack>): Boolean = preparation.download(packs)
}
