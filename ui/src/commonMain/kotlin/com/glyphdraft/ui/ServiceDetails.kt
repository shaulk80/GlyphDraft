package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.audio_leaves_device
import com.glyphdraft.ui.resources.image_leaves_device
import com.glyphdraft.ui.resources.service_model
import com.glyphdraft.ui.resources.service_terms
import com.glyphdraft.ui.resources.text_leaves_device
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the user gets to know about an online service in one step; the same for reading, speech and translating. */
internal data class ServiceDetails(
    val id: String,
    val name: String,
    /** What to know when choosing it; null when its models say it. */
    val note: ServiceFact?,
    val dataUse: ServiceFact,
    val conditions: List<ServiceFact>,
    val termsUrl: String,
    /** The models that work in this step; null where the app does not name one. */
    val models: OnlineModels? = null,
)

internal fun OnlineReader.details() = ServiceDetails(id, name, note, dataUse, conditions, termsUrl, models)

internal fun OnlineRecognizer.details() = ServiceDetails(id, name, note, dataUse, conditions, termsUrl)

internal fun OnlineTranslator.details() = ServiceDetails(id, name, note, dataUse, conditions, termsUrl, models)

/** What the service with [serviceId] does in each step that it offers. */
internal fun AppState.detailsOf(serviceId: String): Map<OnlineStep, ServiceDetails> {
    val offered =
        mapOf(
            OnlineStep.Reading to onlineReaders.map { it.details() },
            OnlineStep.Speech to onlineRecognizers.map { it.details() },
            OnlineStep.Translation to onlineTranslators.map { it.details() },
        )
    return offered.mapNotNull { (step, services) -> services.firstOrNull { it.id == serviceId }?.let { step to it } }.toMap()
}

/** The mark that says that what [step] works on will not stay on the device but goes to a service. */
internal fun leavesDeviceNote(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.image_leaves_device
        OnlineStep.Speech -> Res.string.audio_leaves_device
        OnlineStep.Translation -> Res.string.text_leaves_device
    }

/** What happens to what is sent to [service], which model works on it and, when it [showsAddress], where the terms are. */
@Composable
internal fun ServiceTerms(service: ServiceDetails, modelId: String? = null, showsAddress: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(textOf(service.dataUse)))
        for (condition in service.conditions) {
            Text(stringResource(textOf(condition)))
        }
        service.models?.let { Text(stringResource(Res.string.service_model, it.chosen(modelId).id), style = MaterialTheme.typography.bodySmall) }
        // Selectable, so the address can be copied into a browser. A "/" at its end would jump to its start in a right-to-left
        // line; it opens without it, too.
        if (showsAddress) {
            SelectionContainer {
                Text(stringResource(Res.string.service_terms, service.termsUrl.trimEnd('/')), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
