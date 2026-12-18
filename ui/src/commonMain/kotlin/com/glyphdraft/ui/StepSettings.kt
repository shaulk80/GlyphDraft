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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.reading
import com.glyphdraft.core.speech
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.Consent
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineStep
import com.glyphdraft.ui.state.SentKind
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.consentsOf

internal const val PLACE_TITLE = "Where it is done"

internal const val ENTER_KEY_LABEL = "Enter a key"

internal const val OPEN_KEYS_LABEL = "Open API keys"

internal const val CONSENTS_TITLE = "What you agreed to send"

internal const val NO_CONSENTS_NOTE = "Nothing yet. You are asked before anything is sent for the first time."

internal const val WITHDRAWN_NOTE =
    "After you withdraw, you are asked again before the next time. What was already sent is not called back."

internal const val WITHDRAW_LABEL = "Withdraw"

private val RowMinHeight: Dp = 48.dp

private const val QUARTER_TURN = 90f

/** What can be set for one step, whichever it is: where it is done, the model of an online service, the models on the device. */
private class StepChoice(
    val onDeviceNote: String,
    val services: List<ServiceDetails>,
    val onChoose: (String?) -> Unit,
    val packs: List<ModelPack>,
    val modelTitle: String = "",
    val modelId: String? = null,
    val onChooseModel: (String) -> Unit = {},
)

private fun choiceOf(step: OnlineStep, state: AppState, controller: AppController): StepChoice =
    when (step) {
        OnlineStep.Reading ->
            StepChoice(
                onDeviceNote = ON_DEVICE_NOTE,
                services = state.onlineReaders.map { it.details() },
                onChoose = controller::chooseReader,
                packs = state.packs.reading(),
                modelTitle = READING_MODEL_TITLE,
                modelId = state.settings.readingModel,
                onChooseModel = controller::chooseReadingModel,
            )
        OnlineStep.Speech ->
            StepChoice(
                onDeviceNote = AUDIO_STAYS_NOTE,
                services = state.onlineRecognizers.map { it.details() },
                onChoose = controller::chooseRecognizer,
                packs = state.packs.speech(),
            )
        OnlineStep.Translation ->
            StepChoice(
                onDeviceNote = TRANSLATE_ON_DEVICE_NOTE,
                services = state.onlineTranslators.map { it.details() },
                onChoose = controller::chooseTranslator,
                packs = state.packs.filter { it.kind == PackKind.Translation },
                modelTitle = TRANSLATION_MODEL_TITLE,
                modelId = state.settings.translationModel,
                onChooseModel = controller::chooseTranslationModel,
            )
    }

/** One step: where it is done, what that means, what the user agreed to send, and the models on the device. */
@Composable
internal fun StepSettings(step: OnlineStep, state: AppState, controller: AppController) {
    val choice = choiceOf(step, state, controller)
    val service = choice.services.firstOrNull { it.id == state.chosenServiceId(step) }
    PlaceBlock(step, choice, service)
    if (service != null) {
        HintCard(leavesDeviceNote(step, service.name))
        KeyRow(service.name, state.keys[service.id], controller)
        service.models?.let { ModelChoice(choice.modelTitle, it, choice.modelId, choice.onChooseModel) }
        if (step == OnlineStep.Reading) {
            CorrectionSetting(state, controller)
        }
        FoldedTerms(step, service, choice.modelId)
    }

    if (choice.services.isNotEmpty()) {
        ConsentBlock(state.consentsOf(step), controller)
    }
    if (choice.packs.isNotEmpty()) {
        ModelPackSection(choice.packs, state, controller)
    }
}

@Composable
private fun PlaceBlock(step: OnlineStep, choice: StepChoice, chosen: ServiceDetails?) {
    SettingsBlock(PLACE_TITLE) {
        RadioOption(
            ON_DEVICE_LABEL,
            selected = chosen == null,
            onSelect = { choice.onChoose(null) },
            note = choice.onDeviceNote,
        )
        for (service in choice.services) {
            RadioOption(
                onlineLabel(service.name),
                selected = service == chosen,
                onSelect = { choice.onChoose(service.id) },
                note = service.note,
            )
        }
        if (step == OnlineStep.Reading) {
            Text(HANDWRITING_NOTE, style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun keyUseLine(serviceName: String, status: KeyStatus?): String =
    when (status) {
        null -> LOOKING_FOR_KEY
        KeyStatus.Stored -> "Your key for $serviceName is used."
        KeyStatus.Missing -> "No key for $serviceName is stored."
        KeyStatus.Unreadable -> "The stored key for $serviceName cannot be read."
    }

/** Whether the chosen service has its key, and the way to the page where the keys are entered. */
@Composable
private fun KeyRow(serviceName: String, status: KeyStatus?, controller: AppController) {
    val openKeys = { controller.showSettingsPage(SettingsPage.ApiKeys) }
    SettingsRow(keyUseLine(serviceName, status)) {
        if (status == KeyStatus.Missing || status == KeyStatus.Unreadable) {
            OutlinedButton(onClick = openKeys) { Text(ENTER_KEY_LABEL) }
        } else {
            TextButton(onClick = openKeys) { Text(OPEN_KEYS_LABEL) }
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
            RadioOption(model.name, selected = model == chosen, onSelect = { onSelect(model.id) }, note = model.note)
        }
    }
}

internal fun termsTitle(step: OnlineStep, serviceName: String): String = "What $serviceName does with ${sentIn(step)}"

/**
 * What happens to the data at [service], folded until it is wanted. A service with conditions starts unfolded: they are
 * to be seen where the service is chosen (decision 0050).
 */
@Composable
private fun FoldedTerms(step: OnlineStep, service: ServiceDetails, modelId: String?) {
    var open by rememberSaveable(step, service.id) { mutableStateOf(service.conditions.isNotEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { open = !open }
                    .semantics { stateDescription = if (open) "Unfolded" else "Folded" }
                    .heightIn(min = RowMinHeight),
        ) {
            Chevron(Modifier.padding(end = 8.dp).rotate(if (open) QUARTER_TURN else 0f))
            Text(termsTitle(step, service.name), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        if (open) {
            ServiceTerms(service, modelId)
        }
    }
}

internal fun consentLine(consent: Consent): String {
    val sent =
        when (consent.kind) {
            SentKind.Images -> "Images"
            SentKind.Audio -> "Audio"
            SentKind.ImageText -> "Text from images"
            SentKind.AudioText -> "Text from audio"
            SentKind.TypedText -> "Text you typed or pasted"
        }
    return "$sent to ${consent.service.name}"
}

/** What a screen reader says for the button, which looks the same in each line. */
internal fun withdrawDescription(consent: Consent): String = "$WITHDRAW_LABEL: ${consentLine(consent)}"

/** The consents given for a step, each of which can be withdrawn. */
@Composable
private fun ConsentBlock(consents: List<Consent>, controller: AppController) {
    SettingsBlock(CONSENTS_TITLE) {
        for (consent in consents) {
            SettingsRow(consentLine(consent)) {
                OutlinedButton(
                    onClick = { controller.withdrawConsent(consent.kind, consent.service.id) },
                    modifier = Modifier.semantics { contentDescription = withdrawDescription(consent) },
                ) {
                    Text(WITHDRAW_LABEL)
                }
            }
        }
        Text(if (consents.isEmpty()) NO_CONSENTS_NOTE else WITHDRAWN_NOTE, style = MaterialTheme.typography.bodySmall)
    }
}

/** A line of text with its action at the end. */
@Composable
private fun SettingsRow(text: String, action: @Composable () -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight),
        ) {
            Text(text, modifier = Modifier.weight(1f))
            action()
        }
        HorizontalDivider()
    }
}
