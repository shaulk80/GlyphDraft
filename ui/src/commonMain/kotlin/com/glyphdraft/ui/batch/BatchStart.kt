package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.BatchStudio
import com.glyphdraft.ui.state.ConsentRequest
import com.glyphdraft.ui.state.Message
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** What has to be settled before a run (decision 0070): the folder, the keys, the consents and the models. */
internal class BatchStart(
    private val app: StateFlow<AppState>,
    private val catalog: ModelCatalog,
    private val picker: BatchFilePicker,
    private val view: MutableStateFlow<BatchView>,
    private val questions: BatchQuestions,
    private val studio: BatchStudio,
) {
    /** True when a run over [entries] may start; false when the user gave it up at a question, or has to enter a key. */
    suspend fun isReady(entries: List<BatchEntry>, target: Language?): Boolean {
        val plan = planOf(entries, app.value, target)
        return folderIsChosen() && servicesAreReady(plan) && isAgreed(plan)
    }

    private suspend fun folderIsChosen(): Boolean = view.value.folder != null || chooseFolder()

    /** False when the user cancelled the dialog, or it could not be shown. */
    suspend fun chooseFolder(): Boolean =
        when (val outcome = picker.chooseFolder(view.value.folder)) {
            is Outcome.Failure -> {
                studio.tell(Message.Failed(outcome.problem))
                false
            }
            is Outcome.Success -> {
                view.update { it.copy(folder = outcome.value ?: it.folder) }
                outcome.value != null
            }
        }

    private suspend fun servicesAreReady(plan: RunPlan): Boolean =
        plan.services.all { service ->
            studio.hasKeyFor(service) && isAgreedTo(ConsentRequest(service, plan.firstStepOf(service)))
        }

    private suspend fun isAgreedTo(request: ConsentRequest): Boolean {
        if (request.service.id in app.value.settings.serviceConsents) {
            return true
        }

        val agreed = questions.ask(BatchQuestion.Consent(request))
        if (agreed) {
            studio.agreeTo(request.service.id)
        }
        return agreed
    }

    /** Asks only when something is sent or downloaded. The same answer counts until the services or the language change. */
    private suspend fun isAgreed(plan: RunPlan): Boolean {
        val packs = catalog.packsNeededFor(plan, app.value.language)
        val known = plan.services.isEmpty() || view.value.agreed == plan.choices
        if (packs.isEmpty() && known) {
            return true
        }

        val agreed = questions.ask(BatchQuestion.Start(plan, packs, view.value.folder.orEmpty()))
        if (!agreed || !studio.download(packs)) {
            return false
        }

        view.update { it.copy(agreed = plan.choices) }
        return true
    }
}
