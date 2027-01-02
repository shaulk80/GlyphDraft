package com.glyphdraft.ui.state

import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.isInstalled
import kotlinx.coroutines.flow.StateFlow

/** Settles what is done with the next recording: the keys, the consents and the models, all before it starts. */
internal class RecordingStart(
    private val state: StateFlow<AppState>,
    private val catalog: ModelCatalog,
    private val questions: RecordingQuestions,
    private val preparation: Preparation,
) {
    /** True when the text is to be translated, as far as the languages are known by now. */
    private val translates: Boolean get() = state.value.run { target != null && target != language }

    /** Null when the user gave it up at a question, or has to enter a key. */
    suspend fun plan(): RecordingPlan? {
        if (!servicesAreReady()) {
            return null
        }

        val missing = RecordingQuestion.Download(speechPacksMissing(), translationPacksMissing())
        val packs = missing.speech + missing.translation
        val answer = if (packs.isEmpty()) RecordingAnswer.Other else questions.ask(missing)
        val goesOn =
            when (answer) {
                RecordingAnswer.Yes -> preparation.download(packs)
                RecordingAnswer.Other -> true
                RecordingAnswer.Cancel -> false
            }
        return if (goesOn) planOfWhatIsThere() else null
    }

    private fun planOfWhatIsThere(): RecordingPlan {
        val writes = state.value.hearsOnline || catalog.speechPacksNeededFor(state.value.language).isEmpty()
        return RecordingPlan(
            live = speechPacksMissing().isEmpty(),
            write = writes,
            translate = writes && translates && translationPacksMissing().isEmpty(),
        )
    }

    /** Live text is always made on the device, and needs the voice detector beside the speech model. */
    private fun speechPacksMissing(): List<ModelPack> =
        catalog.speechPacksNeededFor(state.value.language) +
            catalog.packs.filter { it.kind == PackKind.VoiceDetection && !catalog.isInstalled(it) }

    /** Empty also while the language is not known: only the text will tell it. */
    private fun translationPacksMissing(): List<ModelPack> {
        val from = state.value.language
        val to = state.value.target
        if (!translates || from == null || to == null || state.value.translatesOnline) {
            return emptyList()
        }

        return catalog.packsNeededForTranslation(from, to).orEmpty()
    }

    private suspend fun servicesAreReady(): Boolean {
        val steps = listOfNotNull(OnlineStep.Speech, OnlineStep.Translation.takeIf { translates })
        return steps.all { step ->
            val service = state.value.onlineServices.firstOrNull { it.id == state.value.chosenServiceId(step) }
            service == null || (preparation.hasKeyFor(service, Message.KeyNeededToRecord(service.name)) && isAgreedTo(step))
        }
    }

    private suspend fun isAgreedTo(step: OnlineStep): Boolean {
        val request = state.value.stepChoices.consentMissingFor(step) ?: return true
        val agreed = questions.ask(RecordingQuestion.Consent(request)) == RecordingAnswer.Yes
        if (agreed) {
            preparation.agreeTo(request.service.id)
        }
        return agreed
    }
}
