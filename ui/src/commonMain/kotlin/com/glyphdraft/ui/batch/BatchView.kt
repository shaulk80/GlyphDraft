package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ConsentRequest

/** The states that the list can be narrowed to. The other two are seen in the order of the list. */
internal val FILTERS = listOf(FileState.Done, FileState.Doubtful, FileState.Untranslated, FileState.Failed)

/** What the batch asks before it goes on. */
internal sealed interface BatchQuestion {
    /** [unfinished] files of the list are not done though a run was begun. */
    data class Remove(val count: Int, val unfinished: Int) : BatchQuestion

    data class EmptyList(val count: Int, val unfinished: Int) : BatchQuestion

    data class Consent(val request: ConsentRequest) : BatchQuestion

    /** The run sends something to a service, or needs [packs] first. The results go to [folder]. */
    data class Start(val plan: RunPlan, val packs: List<ModelPack>, val folder: String) : BatchQuestion

    /** The files called [names] are not translated yet, because [packs] are missing. */
    data class TranslateRest(val names: List<String>, val packs: List<ModelPack>) : BatchQuestion

    /** The text of the file called [name] would take the place of the user's own words in the studio. */
    data class Replace(val name: String, val typed: Boolean) : BatchQuestion
}

/** What the user chose on the batch screen, apart from the list and the run ([BatchState]). */
internal data class BatchView(
    val selection: FileSelection = FileSelection(),
    /** Only the files in this state show; null for all. */
    val filter: FileState? = null,
    /** The folder for the results; null as long as none was chosen. */
    val folder: String? = null,
    val joined: Boolean = false,
    val joinedName: String = "texts",
    /** Waits for an answer. */
    val question: BatchQuestion? = null,
    /** True from "Start" until the run begins or is given up, and while a dialog of the system is open. */
    val preparing: Boolean = false,
    /** What the last answer to [BatchQuestion.Start] was about. */
    val agreed: RunChoices? = null,
) {
    /** The filter without one that would hide every file. */
    fun filterOf(batch: BatchState): FileState? = filter?.takeIf { batch.inState(it).isNotEmpty() }

    fun shown(batch: BatchState): List<BatchEntry> = filterOf(batch)?.let(batch::inState) ?: batch.entries

    /** True when the list and the options may be changed. */
    fun canChange(batch: BatchState): Boolean = batch.isIdle && !preparing && question == null

    /** With a filter on, the neighbours of a file are hidden, so nothing is moved then. */
    fun canMove(batch: BatchState): Boolean = canChange(batch) && filterOf(batch) == null

    /** True while a joined file is being made: its kind and its language stay until "Do all again". */
    fun isFixed(batch: BatchState): Boolean = joined && batch.joinedEntry != null

    /** The language of the translations: the one chosen in the [app], unless a joined file that was begun has one. */
    fun targetOf(batch: BatchState, app: AppState): Language? = if (isFixed(batch)) batch.joinedEntry?.target else app.target
}

/** A file whose text is in a joined file. */
private val BatchState.joinedEntry: BatchEntry? get() = entries.firstOrNull { it.saved?.joined == true }

/** True when something became of a file, so that there is something to say about the run. */
internal val BatchState.isBegun: Boolean get() = entries.any { it.state in FILTERS || it.saved != null }

/** The models that files still wait for with the translation on the device; none when a service translates now. */
internal fun BatchState.packsStillMissing(app: AppState): List<ModelPack> =
    if (app.translatesOnline) emptyList() else missingPacks.filterNot(app::isInstalled)

/** True when "Try again" makes sense: a file whose translation lacks a model has the offer to download it. */
internal fun BatchEntry.canRetry(app: AppState): Boolean =
    when (state) {
        FileState.Failed -> true
        FileState.Untranslated -> app.translatesOnline || missing.all(app::isInstalled)
        else -> false
    }
