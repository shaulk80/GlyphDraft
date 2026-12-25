package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.consent_withdrawn_note
import com.glyphdraft.ui.resources.key_field_for
import com.glyphdraft.ui.resources.key_looking
import com.glyphdraft.ui.resources.key_missing
import com.glyphdraft.ui.resources.key_new
import com.glyphdraft.ui.resources.key_not_used
import com.glyphdraft.ui.resources.key_remove
import com.glyphdraft.ui.resources.key_remove_for
import com.glyphdraft.ui.resources.key_remove_note
import com.glyphdraft.ui.resources.key_remove_title
import com.glyphdraft.ui.resources.key_save
import com.glyphdraft.ui.resources.key_save_for
import com.glyphdraft.ui.resources.key_stored
import com.glyphdraft.ui.resources.key_unreadable
import com.glyphdraft.ui.resources.key_used_for
import com.glyphdraft.ui.resources.key_yours
import com.glyphdraft.ui.resources.keys_note
import com.glyphdraft.ui.resources.remove
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineService
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val KeyFieldMaxWidth: Dp = 460.dp

/** Whether a key is stored. */
internal fun storedLine(status: KeyStatus?): StringResource =
    when (status) {
        null -> Res.string.key_looking
        KeyStatus.Stored -> Res.string.key_stored
        KeyStatus.Missing -> Res.string.key_missing
        KeyStatus.Unreadable -> Res.string.key_unreadable
    }

/** Whether a key is stored, and the [steps] that use it now. */
@Composable
private fun keyLine(status: KeyStatus?, steps: List<OnlineStep>): String {
    val used =
        if (steps.isEmpty()) {
            stringResource(Res.string.key_not_used)
        } else {
            stringResource(Res.string.key_used_for, steps.map { stringResource(titleOf(it)) }.joinToString())
        }
    return "${stringResource(storedLine(status))} $used"
}

/** The user's own key for each online service of the app, and whether data may be sent there. */
@Composable
internal fun ApiKeySettings(state: AppState, controller: AppController) {
    Text(stringResource(Res.string.keys_note))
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
        Text(stringResource(Res.string.consent_withdrawn_note), style = MaterialTheme.typography.bodySmall)
    }
}

/** Enter, replace or remove the user's own key. What is typed stays in this field only and is dropped once it is stored. */
@Composable
private fun ApiKeyField(service: OnlineService, status: KeyStatus?, controller: AppController) {
    var typed by remember { mutableStateOf("") }
    // The page has the same field and buttons for every service, so a screen reader names the service with each of them.
    val fieldDescription = stringResource(Res.string.key_field_for, service.name)
    val saveDescription = stringResource(Res.string.key_save_for, service.name)
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        label = { Text(stringResource(if (status == KeyStatus.Stored) Res.string.key_new else Res.string.key_yours)) },
        // A key is Latin letters and signs, so it goes from left to right; it stands under its label in every language.
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr, textAlign = if (isRightToLeft()) TextAlign.Right else TextAlign.Left),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier =
            Modifier
                .widthIn(max = KeyFieldMaxWidth)
                .fillMaxWidth()
                .semantics { contentDescription = fieldDescription },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MainButton(
            stringResource(Res.string.key_save),
            onClick = { controller.saveApiKey(service.id, typed) { typed = "" } },
            enabled = typed.isNotBlank(),
            modifier = Modifier.semantics { contentDescription = saveDescription },
        )
        RemoveKeyButton(service, enabled = status == KeyStatus.Stored || status == KeyStatus.Unreadable, controller)
    }
}

/** "Remove key" and the question it asks first, so that one wrong click does not lose the key. */
@Composable
private fun RemoveKeyButton(service: OnlineService, enabled: Boolean, controller: AppController) {
    // Saveable, so the question stays when an Android screen is rotated.
    var asking by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(Res.string.key_remove_for, service.name)
    OutlinedAction(
        stringResource(Res.string.key_remove),
        onClick = { asking = true },
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    )
    if (!asking) {
        return
    }

    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(Res.string.key_remove_title)) },
        text = { Text(stringResource(Res.string.key_remove_note, service.name)) },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                controller.removeApiKey(service.id)
            }) { Text(stringResource(Res.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(Res.string.cancel)) } },
    )
}
