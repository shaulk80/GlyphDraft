package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.OnlineService
import com.glyphdraft.ui.state.packsNeededFor
import com.glyphdraft.ui.state.packsNeededForTranslation
import com.glyphdraft.ui.state.speechPacksNeededFor

/** What the user agrees to with an answer to the question before a run; after a change of it the question comes again. */
internal data class RunChoices(val target: Language?, val services: Map<OnlineStep, OnlineService>)

/** What the next run does with its files: how many of them go through each step, and which service gets them there. */
internal data class RunPlan(
    /** All files of the run. */
    val files: Int,
    /** The images that are still to be read, and the audio files that are still to be written down. */
    val images: Int,
    val audio: Int,
    /** Null when nothing is translated. */
    val target: Language?,
    /** The service of each step that is not done on the device, also of one that no file goes through. */
    private val chosen: Map<OnlineStep, OnlineService>,
) {
    val choices: RunChoices get() = RunChoices(target, chosen)

    /** The services that get something in this run, each once. */
    val services: List<OnlineService> get() = OnlineStep.entries.mapNotNull { serviceOf(it) }.distinct()

    /** How many files go through [step]. */
    fun countOf(step: OnlineStep): Int =
        when (step) {
            OnlineStep.Reading -> images
            OnlineStep.Speech -> audio
            OnlineStep.Translation -> if (target == null) 0 else files
        }

    /** The service that gets files, or their texts, in [step]; null when it is done on the device or no file goes through it. */
    fun serviceOf(step: OnlineStep): OnlineService? = chosen[step].takeIf { countOf(step) > 0 }

    /** The step for which [service] is asked for first. */
    fun firstStepOf(service: OnlineService): OnlineStep = OnlineStep.entries.first { serviceOf(it) == service }
}

/** What a run over [entries] would do with what is chosen in the [app] now. A text that is there is not taken again. */
internal fun planOf(entries: List<BatchEntry>, app: AppState, target: Language?): RunPlan {
    val untaken = entries.filter { it.text == null }
    val services = app.onlineServices.associateBy { it.id }
    val chosen = OnlineStep.entries.mapNotNull { step -> services[app.chosenServiceId(step)]?.let { step to it } }.toMap()
    return RunPlan(
        files = entries.size,
        images = untaken.count { it.file.kind == InputKind.Image },
        audio = untaken.count { it.file.kind == InputKind.Audio },
        target = target,
        chosen = chosen,
    )
}

/**
 * The models that are missing for sure before the run of [plan], whose files are in [language]. With auto-detect (null)
 * those of the translation are known only when a text is there: such a file stays [FileState.Untranslated].
 */
internal fun ModelCatalog.packsNeededFor(plan: RunPlan, language: Language?): List<ModelPack> {
    val reading = if (plan.isDoneHere(OnlineStep.Reading)) packsNeededFor(language) else emptyList()
    val speech = if (plan.isDoneHere(OnlineStep.Speech)) speechPacksNeededFor(language) else emptyList()
    val translates = plan.isDoneHere(OnlineStep.Translation) && language != null && plan.target != null && plan.target != language
    val translation = if (translates) packsNeededForTranslation(language, plan.target).orEmpty() else emptyList()
    return (reading + speech + translation).distinct()
}

private fun RunPlan.isDoneHere(step: OnlineStep): Boolean = countOf(step) > 0 && serviceOf(step) == null
