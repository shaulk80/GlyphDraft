package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeyStatus

internal const val ON_DEVICE_LABEL = "On this device"

internal const val ON_DEVICE_NOTE = "Images are never uploaded; only the language models are downloaded, once."

internal const val HANDWRITING_NOTE =
    "Handwriting read on this device is experimental in Russian, German, French, Spanish, Chinese and Japanese, and poor in Hebrew."

internal const val ASKED_ONCE_NOTE = "You are asked once. In Settings you can go back to reading on this device."

internal const val READING_MODEL_TITLE = "Model that reads"

internal const val API_KEY_LABEL = "API key"

internal const val REMOVE_KEY_LABEL = "Remove key"

internal const val REMOVE_KEY_TITLE = "Remove the API key?"

internal const val CONFIRM_REMOVE_LABEL = "Remove"

internal fun removeKeyQuestion(reader: OnlineReader): String =
    "The key for ${reader.name} is deleted from this device. To read online again you have to enter it again."

internal fun onlineLabel(reader: OnlineReader): String = "Online: ${reader.name}"

internal fun leavesDeviceNote(reader: OnlineReader): String =
    "Online reading: the image leaves this device and is sent to ${reader.name}."

internal fun consentTitle(reader: OnlineReader): String = "Send images to ${reader.name}?"

internal fun keyLine(status: KeyStatus?): String =
    when (status) {
        null -> "Looking for a stored key…"
        KeyStatus.Stored -> "A key is stored. It is not shown again."
        KeyStatus.Missing -> "No key is stored. Reading online needs your own key."
        KeyStatus.Unreadable -> "The stored key cannot be read. Enter it again."
    }

/** The settings of where images are read: on the device (the default) or by one of the online readers. */
@Composable
internal fun ReadingSection(state: AppState, controller: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reading", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RadioOption(ON_DEVICE_LABEL, selected = !state.readsOnline, onSelect = { controller.chooseReader(null) })
            for (reader in state.onlineReaders) {
                RadioOption(onlineLabel(reader), selected = reader == state.chosenReader, onSelect = { controller.chooseReader(reader.id) })
            }
        }
        Text(HANDWRITING_NOTE, style = MaterialTheme.typography.bodySmall)
        val reader = state.chosenReader
        if (reader == null) {
            Text(ON_DEVICE_NOTE)
            state.hintReader?.let { HintReaderKey(it, state.keys[it.id], controller) }
        } else {
            LeavesDeviceMark(reader)
            ModelChoice(READING_MODEL_TITLE, reader.models, state.settings.readingModel, controller::chooseReadingModel)
            ReaderTerms(reader, state.settings.readingModel)
            ApiKeyField(reader, state.keys[reader.id], controller)
            CorrectionSetting(state, controller)
        }
    }
}

/** The models of a service to choose between for one step; shows nothing when there is only one. */
@Composable
internal fun ModelChoice(title: String, models: OnlineModels, chosenId: String?, onSelect: (String) -> Unit) {
    if (models.others.isEmpty()) {
        return
    }

    val chosen = models.chosen(chosenId)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        for (model in models.all) {
            RadioOption(model.name, selected = model == chosen, onSelect = { onSelect(model.id) }, note = model.note)
        }
    }
}

/**
 * Where the key of the reader that the hint of a doubted reading offers can be entered while images are read on the
 * device, without switching to online reading (decision 0031).
 */
@Composable
private fun HintReaderKey(reader: OnlineReader, status: KeyStatus?, controller: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(hintKeyNote(reader), style = MaterialTheme.typography.bodySmall)
        ApiKeyField(reader, status, controller)
    }
}

internal fun hintKeyNote(reader: OnlineReader): String =
    "When a page looks wrong, you can read it once with ${reader.name}. Its key is used only then; an image is sent only after you agree."

/** The mark that says that an image will not stay on the device. */
@Composable
internal fun LeavesDeviceMark(reader: OnlineReader) {
    HintCard(leavesDeviceNote(reader))
}

/** What happens to an image at [reader], which model reads it and where the terms are. */
@Composable
private fun ReaderTerms(reader: OnlineReader, model: String?) {
    ServiceTerms(reader.dataUse, reader.models.chosen(model), reader.termsUrl)
}

/** What happens to what is sent, which model works on it and where the terms are; shared by reading and translating. */
@Composable
internal fun ServiceTerms(dataUse: String, model: OnlineModel, termsUrl: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(dataUse)
        Text("Model: ${model.id}", style = MaterialTheme.typography.bodySmall)
        // Selectable, so the address can be copied into a browser.
        SelectionContainer { Text("Terms: $termsUrl", style = MaterialTheme.typography.bodySmall) }
    }
}

/** Enter, replace or remove the user's own key. What is typed stays in this field only and is dropped once it is stored. */
@Composable
private fun ApiKeyField(reader: OnlineReader, status: KeyStatus?, controller: AppController) {
    var typed by remember(reader.id) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(API_KEY_LABEL) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(keyLine(status), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { controller.saveApiKey(reader.id, typed) { typed = "" } }, enabled = typed.isNotBlank()) {
                Text("Save key")
            }
            val removable = status == KeyStatus.Stored || status == KeyStatus.Unreadable
            RemoveKeyButton(reader, removable, controller)
        }
    }
}

/** "Remove key" and the question it asks first, so that one wrong click does not lose the key. */
@Composable
private fun RemoveKeyButton(reader: OnlineReader, enabled: Boolean, controller: AppController) {
    // Saveable, so the question stays when an Android screen is rotated.
    var asking by rememberSaveable(reader.id) { mutableStateOf(false) }
    OutlinedButton(onClick = { asking = true }, enabled = enabled) { Text(REMOVE_KEY_LABEL) }
    if (!asking) {
        return
    }

    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(REMOVE_KEY_TITLE) },
        text = { Text(removeKeyQuestion(reader)) },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                controller.removeApiKey(reader.id)
            }) { Text(CONFIRM_REMOVE_LABEL) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } },
    )
}

/** Asks before the first image goes to a reader. Shows nothing without a question. */
@Composable
internal fun ConsentDialog(state: AppState, controller: AppController) {
    val reader = state.consentPrompt
    if (reader == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissConsent,
        title = { Text(consentTitle(reader)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReaderTerms(reader, state.settings.readingModel)
                Text(ASKED_ONCE_NOTE)
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissConsent) { Text("Cancel") } },
    )
}
