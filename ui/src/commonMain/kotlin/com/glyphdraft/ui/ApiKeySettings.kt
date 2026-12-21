package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineService
import com.glyphdraft.ui.state.OnlineStep

internal const val API_KEYS_NOTE =
    "One key for each service, used by every step that you give to it. A key is stored on this device and not shown again. " +
        "On Windows and Linux the file is readable by your user account and not encrypted."

internal const val LOOKING_FOR_KEY = "Looking for a stored key…"

internal const val SAVE_KEY_LABEL = "Save key"

internal const val REMOVE_KEY_LABEL = "Remove key"

internal const val REMOVE_KEY_TITLE = "Remove the API key?"

internal const val CONFIRM_REMOVE_LABEL = "Remove"

private val KeyFieldMaxWidth: Dp = 460.dp

// The page has the same field and buttons for every service, so a screen reader names the service with each of them.
internal fun keyFieldDescription(serviceName: String): String = "API key for $serviceName"

internal fun saveKeyDescription(serviceName: String): String = "$SAVE_KEY_LABEL for $serviceName"

internal fun removeKeyDescription(serviceName: String): String = "$REMOVE_KEY_LABEL for $serviceName"

internal fun removeKeyQuestion(serviceName: String): String =
    "The key for $serviceName is deleted from this device, for every step that uses $serviceName."

/** Whether a key is stored, and the [steps] that use it now. */
internal fun keyLine(status: KeyStatus?, steps: List<OnlineStep>): String {
    val stored =
        when (status) {
            null -> LOOKING_FOR_KEY
            KeyStatus.Stored -> "A key is stored."
            KeyStatus.Missing -> "No key is stored."
            KeyStatus.Unreadable -> "The stored key cannot be read. Enter it again."
        }
    val used = if (steps.isEmpty()) "Not used by any step now." else "Used for: ${steps.joinToString { it.name }}."
    return "$stored $used"
}

/** The user's own key for each online service of the app, and whether data may be sent there. */
@Composable
internal fun ApiKeySettings(state: AppState, controller: AppController) {
    Text(API_KEYS_NOTE)
    for (service in state.onlineServices) {
        key(service.id) {
            SettingsBlock(service.name) {
                val status = state.keys[service.id]
                Text(keyLine(status, state.stepsOf(service.id)), style = MaterialTheme.typography.bodySmall)
                ApiKeyField(service, status, controller)
                ConsentRow(service, service.id in state.settings.serviceConsents, controller)
            }
        }
    }
    if (state.settings.serviceConsents.isNotEmpty()) {
        Text(WITHDRAWN_NOTE, style = MaterialTheme.typography.bodySmall)
    }
}

/** Enter, replace or remove the user's own key. What is typed stays in this field only and is dropped once it is stored. */
@Composable
private fun ApiKeyField(service: OnlineService, status: KeyStatus?, controller: AppController) {
    var typed by remember { mutableStateOf("") }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        label = { Text(if (status == KeyStatus.Stored) "New key" else "Your key") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier =
            Modifier
                .widthIn(max = KeyFieldMaxWidth)
                .fillMaxWidth()
                .semantics { contentDescription = keyFieldDescription(service.name) },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MainButton(
            SAVE_KEY_LABEL,
            onClick = { controller.saveApiKey(service.id, typed) { typed = "" } },
            enabled = typed.isNotBlank(),
            modifier = Modifier.semantics { contentDescription = saveKeyDescription(service.name) },
        )
        RemoveKeyButton(service, enabled = status == KeyStatus.Stored || status == KeyStatus.Unreadable, controller)
    }
}

/** "Remove key" and the question it asks first, so that one wrong click does not lose the key. */
@Composable
private fun RemoveKeyButton(service: OnlineService, enabled: Boolean, controller: AppController) {
    // Saveable, so the question stays when an Android screen is rotated.
    var asking by rememberSaveable { mutableStateOf(false) }
    OutlinedAction(
        REMOVE_KEY_LABEL,
        onClick = { asking = true },
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = removeKeyDescription(service.name) },
    )
    if (!asking) {
        return
    }

    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(REMOVE_KEY_TITLE) },
        text = { Text(removeKeyQuestion(service.name)) },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                controller.removeApiKey(service.id)
            }) { Text(CONFIRM_REMOVE_LABEL) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } },
    )
}
