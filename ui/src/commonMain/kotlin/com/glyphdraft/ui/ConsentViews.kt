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
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.consent_audio_title
import com.glyphdraft.ui.resources.consent_given
import com.glyphdraft.ui.resources.consent_given_where
import com.glyphdraft.ui.resources.consent_images_title
import com.glyphdraft.ui.resources.consent_not_given
import com.glyphdraft.ui.resources.consent_once_note
import com.glyphdraft.ui.resources.consent_scope
import com.glyphdraft.ui.resources.consent_send
import com.glyphdraft.ui.resources.consent_text_title
import com.glyphdraft.ui.resources.consent_title
import com.glyphdraft.ui.resources.consent_withdraw
import com.glyphdraft.ui.resources.consent_withdraw_for
import com.glyphdraft.ui.resources.consent_your_audio
import com.glyphdraft.ui.resources.consent_your_images
import com.glyphdraft.ui.resources.consent_your_text
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ConsentRequest
import com.glyphdraft.ui.state.OnlineService
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun sentOverallIn(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.consent_your_images
        OnlineStep.Speech -> Res.string.consent_your_audio
        OnlineStep.Translation -> Res.string.consent_your_text
    }

private fun sectionTitle(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.consent_images_title
        OnlineStep.Speech -> Res.string.consent_audio_title
        OnlineStep.Translation -> Res.string.consent_text_title
    }

/** Whether the user agreed to send data to a service, and where that is changed. */
internal fun consentLine(agreed: Boolean): StringResource =
    if (agreed) Res.string.consent_given_where else Res.string.consent_not_given

/** Asks before the first data goes to a service. Shows nothing without a question. */
@Composable
internal fun ConsentDialog(state: AppState, controller: AppController) {
    state.consentPrompt?.let { ConsentDialog(it, state, onAgree = controller::confirmConsent, onRefuse = controller::dismissConsent) }
}

@Composable
internal fun ConsentDialog(request: ConsentRequest, state: AppState, onAgree: () -> Unit, onRefuse: () -> Unit) {
    AlertDialog(
        onDismissRequest = onRefuse,
        title = { Text(stringResource(Res.string.consent_title, request.service.name)) },
        text = { ConsentQuestion(request, state) },
        confirmButton = { TextButton(onClick = onAgree) { Text(stringResource(Res.string.consent_send)) } },
        dismissButton = { TextButton(onClick = onRefuse) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** What the service does with each kind of data, beginning with the step that waits. */
@Composable
private fun ConsentQuestion(request: ConsentRequest, state: AppState) {
    val details = state.detailsOf(request.service.id)
    val steps = details.keys.sortedByDescending { it == request.step }
    // What an answer covers: everything that the service can get in the steps it offers.
    val sent = steps.sorted().map { stringResource(sentOverallIn(it)) }.joinToString()
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.consent_scope, request.service.name, sent))
        for ((index, step) in steps.withIndex()) {
            val service = details.getValue(step)
            // Most conditions are the same in every step, and so are the terms: they are said once.
            val said = steps.take(index).map { details.getValue(it) }
            Text(stringResource(sectionTitle(step)), style = MaterialTheme.typography.titleSmall)
            service.note?.let { Text(stringResource(textOf(it))) }
            ServiceTerms(
                service.copy(conditions = service.conditions - said.flatMap { it.conditions }.toSet()),
                state.modelIdOf(step),
                showsAddress = said.none { it.termsUrl == service.termsUrl },
            )
        }
        Text(stringResource(Res.string.consent_once_note))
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
        Text(stringResource(consentLine(agreed = false), service.name), style = MaterialTheme.typography.bodySmall)
        return
    }

    // The button looks the same for each service, so a screen reader names the service with it.
    val description = stringResource(Res.string.consent_withdraw_for, service.name)
    SettingsRow(stringResource(Res.string.consent_given, service.name)) {
        OutlinedAction(
            stringResource(Res.string.consent_withdraw),
            onClick = { controller.withdrawConsent(service.id) },
            modifier = Modifier.semantics { contentDescription = description },
        )
    }
}
