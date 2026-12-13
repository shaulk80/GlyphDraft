package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import kotlinx.coroutines.launch

/** The recognised text with the language it was read in, the choices of which text to show, plus copy and save. */
@Composable
fun ResultScreen(state: AppState, controller: AppController) {
    val result = state.result
    CenteredColumn {
        if (result == null) {
            Text("Nothing recognised yet.")
        } else {
            ResultContent(result, state, controller)
        }
    }
}

@Composable
private fun ResultContent(result: RecognitionResult, state: AppState, controller: AppController) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val translation = state.translation
    var showOriginal by remember(translation) { mutableStateOf(false) }
    val shownTranslation = translation.takeIf { !showOriginal }
    // The text of the input that was chosen, as written or corrected.
    val original = state.shownText ?: result.asWritten
    val shownText = shownTranslation?.text ?: original.text

    Text(languageLine(result), style = MaterialTheme.typography.titleMedium)
    Text(readStepLine(state), style = MaterialTheme.typography.bodyMedium)
    // The language of speech is often detected, so what to expect of the device's model is said here too.
    if (state.takesAudio && state.heardBy == null) {
        speechAccuracyNote(state, result.language)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    // Warns that the text below is probably wrong and says what to try; the text stays visible and can still be copied.
    if (result.lowQuality) {
        HintCard(LOW_QUALITY_HINT) {
            if (state.canRetake) {
                Button(onClick = controller::openCamera, enabled = !state.busy && !state.asking) { Text(RETAKE_LABEL) }
                Text(RETAKE_NOTE, style = MaterialTheme.typography.bodySmall)
            }
            if (state.canInstallMissingReaders) {
                Button(onClick = controller::installMissingReaders, enabled = !state.busy && !state.asking) {
                    Text(installMissingLabel(state.missingReadingPacks))
                }
            }
            val reader = state.hintReader
            if (state.canReadOnline && reader != null) {
                Button(onClick = controller::readOnline, enabled = !state.busy && !state.asking) { Text(readOnlineLabel(reader)) }
                Text(readOnlineNote(reader), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    CorrectionHeader(state, controller)
    TranslationControls(result, state, controller)
    if (translation != null) {
        TranslationHeader(translation, state, showOriginal, onShowOriginal = { showOriginal = it })
    }
    Surface(
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        ResultText(shownText, Modifier.padding(16.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = {
            scope.launch {
                clipboard.setClipEntry(plainTextClipEntry(shownText))
                controller.showCopied()
            }
        }) { Text("Copy") }
        OutlinedButton(onClick = { controller.saveResult(translated = shownTranslation != null) }, enabled = !state.busy) { Text("Save as…") }
    }
}

/**
 * The text, selectable with the mouse or the keyboard. A read-only text field rather than a `SelectionContainer`: it
 * takes the standard shortcuts of a text field (Ctrl+C and Ctrl+Insert to copy, Ctrl+A to select all), where the
 * container copies on Ctrl+C only (hand test, finding 2). The direction follows the first strong character (on the
 * desktop that of the whole text, not of each line), so Hebrew reads right to left, sits at the right edge and keeps
 * its full stop at the left end (finding 14).
 */
@Composable
private fun ResultText(text: String, modifier: Modifier = Modifier) {
    BasicTextField(
        value = text,
        onValueChange = {},
        readOnly = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = LocalContentColor.current,
            textAlign = TextAlign.Start,
            textDirection = TextDirection.Content,
        ),
        cursorBrush = SolidColor(Color.Transparent),
        visualTransformation = drawnLineBreaks,
        modifier = modifier.fillMaxWidth(),
    )
}

internal const val LOW_QUALITY_HINT =
    "This text looks wrong. The language models for this image may not be installed, or another language was chosen. " +
        "Install the models in Settings or choose the language of the image, then read it again."

internal const val RETAKE_LABEL = "Retake photo"

internal const val RETAKE_NOTE = "A dark or blurred photo reads badly: take it again in more light and hold the phone steady."

internal fun installMissingLabel(packs: List<ModelPack>): String =
    "Install ${packs.joinToString { it.displayName }} (${megabytes(packs.sumOf { it.sizeBytes })}) and read again"

internal fun readOnlineLabel(reader: OnlineReader): String = "Read with ${reader.name}"

internal fun readOnlineNote(reader: OnlineReader): String =
    "Once, for this image: it is sent to ${reader.name}. Reading stays on this device afterwards."

private fun languageLine(result: RecognitionResult): String {
    val how = if (result.detected) "detected" else "chosen"
    return "Language: ${result.language.displayName} ($how)"
}
