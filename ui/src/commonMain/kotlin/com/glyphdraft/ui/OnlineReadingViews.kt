package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState

internal const val ON_DEVICE_NOTE = "Images are never uploaded; only the language models are downloaded, once."

internal const val HANDWRITING_NOTE =
    "Handwriting read on this device is experimental in Russian, German, French, Spanish, Chinese and Japanese, and poor in Hebrew."

internal const val READING_MODEL_TITLE = "Model that reads"

internal fun consentTitle(reader: OnlineReader): String = "Send images to ${reader.name}?"

/** What the user should know when choosing a service, above its terms in the question before the first upload. */
@Composable
internal fun ServiceNote(note: String) {
    if (note.isNotEmpty()) {
        Text(note)
    }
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
                ServiceNote(reader.note)
                ServiceTerms(reader.details(), state.settings.readingModel)
                Text(ASKED_ONCE_NOTE)
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissConsent) { Text("Cancel") } },
    )
}
