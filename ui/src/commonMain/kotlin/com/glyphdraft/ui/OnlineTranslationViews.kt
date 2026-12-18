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
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.TextOrigin

internal const val TRANSLATE_ON_DEVICE_NOTE = "Text is translated on this device; only the language models are downloaded, once."

internal const val TRANSLATION_MODEL_TITLE = "Model that translates"

internal const val TEXT_ASKED_APART_NOTE =
    "You are asked separately for text from images, text from audio, and text you typed or pasted."

internal const val AUDIO_TEXT_ONLY_NOTE = "Only the text of the speech goes to the translator, not the audio."

internal const val TRANSLATED_HERE_LINE = "Translated on this device."

internal const val READ_HERE_LINE = "Read on this device."

internal const val HEARD_HERE_LINE = "Heard on this device; the audio was not sent."

internal fun translationConsentTitle(
    translator: OnlineTranslator,
    origin: TextOrigin = TextOrigin.Image,
): String {
    val text =
        when (origin) {
            TextOrigin.Image -> "text"
            TextOrigin.Audio -> "text from audio"
            TextOrigin.Typed -> "text you typed or pasted"
        }
    return "Send $text to ${translator.name}?"
}

internal fun translatingLine(translator: OnlineTranslator?): String =
    if (translator == null) "Translating…" else "Translating online with ${translator.name}…"

/** [models] are the names of those that answered; none leaves the model out. */
internal fun translatedOnlineLine(translator: OnlineTranslator, models: List<String> = emptyList()): String =
    "Translated online by ${translator.name}${withModels(models)}: the text was sent there."

internal fun readOnlineLine(readerName: String, model: String? = null): String =
    "Read online by $readerName${withModels(listOfNotNull(model))}: the image was sent there."

private fun withModels(models: List<String>): String {
    if (models.isEmpty()) {
        return ""
    }

    return ", model ${models.joinToString(" and ")}"
}

/** Asks before the first text goes to a translator. Shows nothing without a question. */
@Composable
internal fun TranslationConsentDialog(state: AppState, controller: AppController) {
    val translator = state.translationConsentPrompt
    if (translator == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissTranslationConsent,
        title = { Text(translationConsentTitle(translator, state.textOrigin)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ServiceNote(translator.note)
                ServiceTerms(translator.details(), state.settings.translationModel)
                if (state.textOrigin == TextOrigin.Audio) {
                    Text(AUDIO_TEXT_ONLY_NOTE)
                }
                Text(TEXT_ASKED_APART_NOTE)
                Text(ASKED_ONCE_NOTE)
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmTranslationConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissTranslationConsent) { Text("Cancel") } },
    )
}

/** What the Result screen says about the step that read the text, in plain words. */
internal fun readStepLine(text: ReadText): String =
    when {
        text.isSpoken -> text.heardBy?.let { heardOnlineLine(it.name) } ?: HEARD_HERE_LINE
        text.readBy != null -> readOnlineLine(text.readBy.name, text.result.onlineModel)
        else -> READ_HERE_LINE
    }

/** What the Result screen says about the step that translated the text, in plain words. */
internal fun translationStepLine(state: AppState): String {
    val translator = state.translatedBy
    if (translator == null) {
        return TRANSLATED_HERE_LINE
    }

    return translatedOnlineLine(translator, state.session.translation?.onlineModels.orEmpty())
}
