package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.core.ThemeMode

/** Where images are read, speech is written down and text is translated, the theme, the default language and translation, and the language models. */
@Composable
fun SettingsScreen(state: AppState, controller: AppController, version: String) {
    CenteredColumn {
        // First, because these decide what leaves the device.
        ReadingSection(state, controller)
        OnlineSpeechSection(state, controller)
        OnlineTranslationSection(state, controller)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            for (mode in ThemeMode.entries) {
                RadioOption(mode.name, selected = state.settings.theme == mode, onSelect = { controller.setTheme(mode) })
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Default language", style = MaterialTheme.typography.titleMedium)
            LanguageDropdown(
                selected = state.settings.defaultLanguage,
                state = state,
                enabled = true,
                onSelected = controller::setDefaultLanguage,
            )
        }
        DefaultTargetSection(state, controller)
        ModelPackSection(state, controller)
        CreditsSection(state)
        Text("GlyphDraft $version", style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The CC-BY 4.0 attribution for the translation models (shown when the models can translate at all; the README has the
 * same words) and the credit for the speech models (when the app takes audio).
 */
@Composable
private fun CreditsSection(state: AppState) {
    val credits = listOfNotNull(TRANSLATION_CREDITS.takeIf { state.targets.isNotEmpty() }, SPEECH_CREDITS.takeIf { state.offersAudio })
    if (credits.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Credits", style = MaterialTheme.typography.titleMedium)
        for (credit in credits) {
            Text(credit)
        }
    }
}

/**
 * Translation models are OPUS-MT models by the Helsinki-NLP group (CC-BY 4.0 or Apache 2.0, treated as CC-BY 4.0), converted
 * to ONNX by Xenova and, for the two Hebrew ones, by a community uploader (decisions 0012 and 0016).
 */
internal const val TRANSLATION_CREDITS =
    "Translation uses OPUS-MT models by Helsinki-NLP (University of Helsinki), licensed CC-BY 4.0, " +
        "converted to ONNX by Xenova and, for the Hebrew models, by R4kSo1997. Changes: int8 quantization and conversion only."

/** Shown when the models can translate at all; changing it also preselects the target on the Home screen. */
@Composable
private fun DefaultTargetSection(state: AppState, controller: AppController) {
    if (state.targets.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Default translation", style = MaterialTheme.typography.titleMedium)
        TargetDropdown(
            selected = state.settings.defaultTarget,
            source = null,
            state = state,
            enabled = true,
            onSelected = controller::setDefaultTarget,
        )
    }
}
