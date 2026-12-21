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
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.OnlineStep

internal const val ON_DEVICE_LABEL = "On this device"

/** What the user gets to know about an online service in one step; the same for reading, speech and translating. */
internal data class ServiceDetails(
    val id: String,
    val name: String,
    val note: String,
    val dataUse: String,
    val conditions: List<String>,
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

internal fun onlineLabel(serviceName: String): String = "Online: $serviceName"

/** What a [step] sends, as in "the image is sent to ...". */
internal fun sentIn(step: OnlineStep): String =
    when (step) {
        OnlineStep.Reading -> "the image"
        OnlineStep.Speech -> "the audio"
        OnlineStep.Translation -> "the text"
    }

/** The mark that says that what [step] works on will not stay on the device. */
internal fun leavesDeviceNote(step: OnlineStep, serviceName: String): String =
    "Leaves this device: ${sentIn(step)} is sent to $serviceName."

/** What happens to what is sent to [service], which model works on it and, when it [showsAddress], where the terms are. */
@Composable
internal fun ServiceTerms(service: ServiceDetails, modelId: String? = null, showsAddress: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(service.dataUse)
        for (condition in service.conditions) {
            Text(condition)
        }
        service.models?.let { Text("Model: ${it.chosen(modelId).id}", style = MaterialTheme.typography.bodySmall) }
        // Selectable, so the address can be copied into a browser.
        if (showsAddress) {
            SelectionContainer { Text("Terms: ${service.termsUrl}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
