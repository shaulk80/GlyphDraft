package com.glyphdraft.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.reading
import com.glyphdraft.core.speech
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.audio_terms_title
import com.glyphdraft.ui.resources.handwriting_note
import com.glyphdraft.ui.resources.image_terms_title
import com.glyphdraft.ui.resources.key_enter
import com.glyphdraft.ui.resources.key_looking
import com.glyphdraft.ui.resources.key_of_service_missing
import com.glyphdraft.ui.resources.key_of_service_unreadable
import com.glyphdraft.ui.resources.key_of_service_used
import com.glyphdraft.ui.resources.keys_open
import com.glyphdraft.ui.resources.on_this_device
import com.glyphdraft.ui.resources.place_online
import com.glyphdraft.ui.resources.place_title
import com.glyphdraft.ui.resources.reading_here_note
import com.glyphdraft.ui.resources.reading_model_title
import com.glyphdraft.ui.resources.speech_here_note
import com.glyphdraft.ui.resources.terms_folded
import com.glyphdraft.ui.resources.terms_open
import com.glyphdraft.ui.resources.text_terms_title
import com.glyphdraft.ui.resources.translation_here_note
import com.glyphdraft.ui.resources.translation_model_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.SettingsPage
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val RowMinHeight: Dp = 48.dp

private const val QUARTER_TURN = 90f

/** What can be set for one step, whichever it is: where it is done, the model of an online service, the models on the device. */
private class StepChoice(
    val onDeviceNote: StringResource,
    val services: List<ServiceDetails>,
    val onChoose: (String?) -> Unit,
    val packs: List<ModelPack>,
    val modelTitle: StringResource? = null,
    val modelId: String? = null,
    val onChooseModel: (String) -> Unit = {},
)

private fun choiceOf(step: OnlineStep, state: AppState, controller: AppController): StepChoice =
    when (step) {
        OnlineStep.Reading ->
            StepChoice(
                onDeviceNote = Res.string.reading_here_note,
                services = state.onlineReaders.map { it.details() },
                onChoose = controller::chooseReader,
                packs = state.packs.reading(),
                modelTitle = Res.string.reading_model_title,
                modelId = state.settings.readingModel,
                onChooseModel = controller::chooseReadingModel,
            )
        OnlineStep.Speech ->
            StepChoice(
                onDeviceNote = Res.string.speech_here_note,
                services = state.onlineRecognizers.map { it.details() },
                onChoose = controller::chooseRecognizer,
                packs = state.packs.speech(),
            )
        OnlineStep.Translation ->
            StepChoice(
                onDeviceNote = Res.string.translation_here_note,
                services = state.onlineTranslators.map { it.details() },
                onChoose = controller::chooseTranslator,
                packs = state.packs.filter { it.kind == PackKind.Translation },
                modelTitle = Res.string.translation_model_title,
                modelId = state.settings.translationModel,
                onChooseModel = controller::chooseTranslationModel,
            )
    }

/** One step: where it is done, what that means, whether the user agreed to it, and the models on the device. */
@Composable
internal fun StepSettings(step: OnlineStep, state: AppState, controller: AppController) {
    val choice = choiceOf(step, state, controller)
    val service = choice.services.firstOrNull { it.id == state.chosenServiceId(step) }
    PlaceBlock(step, choice, service)
    if (service != null) {
        HintCard(stringResource(leavesDeviceNote(step), service.name))
        KeyRow(service.name, state.keys[service.id], controller)
        val agreed = service.id in state.settings.serviceConsents
        Text(stringResource(consentLine(agreed), service.name), style = MaterialTheme.typography.bodySmall)
        if (service.models != null && choice.modelTitle != null) {
            ModelChoice(stringResource(choice.modelTitle), service.models, choice.modelId, choice.onChooseModel)
        }
        if (step == OnlineStep.Reading) {
            CorrectionSetting(state, controller)
        }
        FoldedTerms(step, service, choice.modelId)
    }

    if (choice.packs.isNotEmpty()) {
        ModelPackSection(choice.packs, state, controller)
    }
}

@Composable
private fun PlaceBlock(step: OnlineStep, choice: StepChoice, chosen: ServiceDetails?) {
    SettingsBlock(stringResource(Res.string.place_title)) {
        RadioOption(
            stringResource(Res.string.on_this_device),
            selected = chosen == null,
            onSelect = { choice.onChoose(null) },
            note = stringResource(choice.onDeviceNote),
        )
        for (service in choice.services) {
            RadioOption(
                stringResource(Res.string.place_online, service.name),
                selected = service == chosen,
                onSelect = { choice.onChoose(service.id) },
                note = service.note?.let { stringResource(textOf(it)) },
            )
        }
        if (step == OnlineStep.Reading) {
            Text(stringResource(Res.string.handwriting_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Whether the key of a service is there to be used. */
internal fun keyUseLine(status: KeyStatus?): StringResource =
    when (status) {
        null -> Res.string.key_looking
        KeyStatus.Stored -> Res.string.key_of_service_used
        KeyStatus.Missing -> Res.string.key_of_service_missing
        KeyStatus.Unreadable -> Res.string.key_of_service_unreadable
    }

/** Whether the chosen service has its key, and the way to the page where the keys are entered. */
@Composable
private fun KeyRow(serviceName: String, status: KeyStatus?, controller: AppController) {
    val openKeys = { controller.showSettingsPage(SettingsPage.ApiKeys) }
    SettingsRow(stringResource(keyUseLine(status), serviceName)) {
        if (status == KeyStatus.Missing || status == KeyStatus.Unreadable) {
            OutlinedAction(stringResource(Res.string.key_enter), openKeys)
        } else {
            TextButton(onClick = openKeys) { Text(stringResource(Res.string.keys_open)) }
        }
    }
}

/** The models of a service to choose between for one step; shows nothing when there is only one. */
@Composable
private fun ModelChoice(title: String, models: OnlineModels, chosenId: String?, onSelect: (String) -> Unit) {
    if (models.others.isEmpty()) {
        return
    }

    val chosen = models.chosen(chosenId)
    SettingsBlock(title) {
        for (model in models.all) {
            RadioOption(
                model.name,
                selected = model == chosen,
                onSelect = { onSelect(model.id) },
                note = model.note?.let { stringResource(textOf(it)) },
            )
        }
    }
}

/** The title over what a service does with what it gets in [step]. */
internal fun termsTitle(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.image_terms_title
        OnlineStep.Speech -> Res.string.audio_terms_title
        OnlineStep.Translation -> Res.string.text_terms_title
    }

/**
 * What happens to the data at [service], folded until it is wanted. A service with conditions starts unfolded: they are
 * to be seen where the service is chosen (decision 0050).
 */
@Composable
private fun FoldedTerms(step: OnlineStep, service: ServiceDetails, modelId: String?) {
    var open by rememberSaveable(step, service.id) { mutableStateOf(service.conditions.isNotEmpty()) }
    val foldState = stringResource(if (open) Res.string.terms_open else Res.string.terms_folded)
    val downwards = if (isRightToLeft()) -QUARTER_TURN else QUARTER_TURN
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { open = !open }
                    .semantics { stateDescription = foldState }
                    .heightIn(min = RowMinHeight),
        ) {
            Chevron(Modifier.padding(end = 8.dp).rotate(if (open) downwards else 0f))
            Text(
                stringResource(termsTitle(step), service.name),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (open) {
            ServiceTerms(service, modelId)
        }
    }
}

/** A line of text with its action at the end. */
@Composable
internal fun SettingsRow(text: String, action: @Composable () -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight).padding(vertical = 4.dp),
        ) {
            Text(text, modifier = Modifier.weight(1f))
            action()
        }
        HorizontalDivider()
    }
}
