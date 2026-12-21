package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ConsentRequest
import com.glyphdraft.ui.state.OnlineService
import com.glyphdraft.ui.state.OnlineStep

/** The last line of the question before the first upload. */
internal const val ASKED_ONCE_NOTE = "You are asked once for each service. You can withdraw this in Settings, \"API keys\"."

internal const val WITHDRAWN_NOTE =
    "After you withdraw, you are asked again before the next time. What was already sent is not called back."

internal const val WITHDRAW_LABEL = "Withdraw"

internal fun consentTitle(serviceName: String): String = "Send data to $serviceName?"

/** What an answer covers: everything that the service can get in the [steps] it offers. */
internal fun consentScope(serviceName: String, steps: Collection<OnlineStep>): String {
    val sent = steps.sorted().joinToString { sentOverallIn(it) }
    return "Your answer covers every step that you give to $serviceName. What it gets there: $sent."
}

private fun sentOverallIn(step: OnlineStep): String =
    when (step) {
        OnlineStep.Reading -> "your images"
        OnlineStep.Speech -> "your audio"
        OnlineStep.Translation -> "your text (from images, from audio, typed or pasted)"
    }

private fun sectionTitle(step: OnlineStep): String =
    when (step) {
        OnlineStep.Reading -> "Images"
        OnlineStep.Speech -> "Audio"
        OnlineStep.Translation -> "Text"
    }

/** Whether the user agreed to send data to the service, and where that is changed. */
internal fun consentLine(serviceName: String, agreed: Boolean): String =
    if (agreed) {
        "You agreed to send data to $serviceName. You can withdraw this under \"API keys\"."
    } else {
        "You are asked before anything is sent to $serviceName for the first time."
    }

internal fun agreedLine(serviceName: String): String = "You agreed to send data to $serviceName."

/** What a screen reader says for the button, which looks the same for each service. */
internal fun withdrawDescription(serviceName: String): String = "$WITHDRAW_LABEL for $serviceName"

/** Asks before the first data goes to a service. Shows nothing without a question. */
@Composable
internal fun ConsentDialog(state: AppState, controller: AppController) {
    val request = state.consentPrompt
    if (request == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissConsent,
        title = { Text(consentTitle(request.service.name)) },
        text = { ConsentQuestion(request, state) },
        confirmButton = { TextButton(onClick = controller::confirmConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissConsent) { Text("Cancel") } },
    )
}

/** What the service does with each kind of data, beginning with the step that waits. */
@Composable
private fun ConsentQuestion(request: ConsentRequest, state: AppState) {
    val details = state.detailsOf(request.service.id)
    val steps = details.keys.sortedByDescending { it == request.step }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(consentScope(request.service.name, steps))
        for ((index, step) in steps.withIndex()) {
            val service = details.getValue(step)
            // Most conditions are the same in every step, and so are the terms: they are said once.
            val said = steps.take(index).map { details.getValue(it) }
            Text(sectionTitle(step), style = MaterialTheme.typography.titleSmall)
            ServiceNote(service.note)
            ServiceTerms(
                service.copy(conditions = service.conditions - said.flatMap { it.conditions }.toSet()),
                state.modelIdOf(step),
                showsAddress = said.none { it.termsUrl == service.termsUrl },
            )
        }
        Text(ASKED_ONCE_NOTE)
    }
}

/** The model the user chose for [step]; null for the default one. */
private fun AppState.modelIdOf(step: OnlineStep): String? =
    when (step) {
        OnlineStep.Reading -> settings.readingModel
        OnlineStep.Speech -> null
        OnlineStep.Translation -> settings.translationModel
    }

/** Whether data may be sent to the [service], with the way to take that back. */
@Composable
internal fun ConsentRow(service: OnlineService, agreed: Boolean, controller: AppController) {
    if (!agreed) {
        Text(consentLine(service.name, agreed = false), style = MaterialTheme.typography.bodySmall)
        return
    }

    SettingsRow(agreedLine(service.name)) {
        OutlinedAction(
            WITHDRAW_LABEL,
            onClick = { controller.withdrawConsent(service.id) },
            modifier = Modifier.semantics { contentDescription = withdrawDescription(service.name) },
        )
    }
}
