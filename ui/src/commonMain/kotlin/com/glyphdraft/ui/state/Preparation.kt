package com.glyphdraft.ui.state

import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.isInstalled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** What only the [AppController] can do for the batch and for a recording, because it holds the jobs and the settings. */
internal interface StudioHelp {
    /** Waits until a step that was cancelled in the studio has let go of its engine. */
    suspend fun awaitEngine()

    fun agreeTo(serviceId: String)

    /** Opens the page of the API keys and says that the one of [service] is [needed]. */
    fun askForKey(service: OnlineService, needed: Message)

    /** Starts the download of [packs], which the user agreed to, in its dialog. */
    fun startDownload(packs: List<ModelPack>)

    /** False when a recording that is not saved would be lost, and the user wants to keep it. */
    suspend fun mayLoseRecording(): Boolean

    /** Another audio file has taken the place of the recording, if there was one: it is deleted. */
    suspend fun dropReplacedRecording()
}

/** Settles the keys and the models before work that is not to be interrupted by a question. */
internal class Preparation(
    private val state: MutableStateFlow<AppState>,
    private val catalog: ModelCatalog,
    private val keyFlow: ApiKeyFlow,
    private val help: StudioHelp,
) : StudioHelp by help {
    /** False when the key has to be entered first; its page shows then, with [needed]. */
    suspend fun hasKeyFor(service: OnlineService, needed: Message): Boolean {
        keyFlow.lookUp(service.id)
        val stored = state.value.keys[service.id] == KeyStatus.Stored
        if (!stored) {
            help.askForKey(service, needed)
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
