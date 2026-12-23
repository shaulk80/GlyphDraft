package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.app_language_title
import com.glyphdraft.ui.resources.start_languages_note
import com.glyphdraft.ui.resources.start_languages_title
import com.glyphdraft.ui.resources.start_text_language
import com.glyphdraft.ui.resources.start_translate_into
import com.glyphdraft.ui.resources.theme_dark
import com.glyphdraft.ui.resources.theme_light
import com.glyphdraft.ui.resources.theme_system
import com.glyphdraft.ui.resources.theme_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal const val ABOUT_APP = "Reads text from images and speech, and translates it."

internal const val APP_LICENSE = "Licensed under Apache-2.0. Source: github.com/shaulk80/GlyphDraft"

/**
 * Translation models are OPUS-MT models by the Helsinki-NLP group (CC-BY 4.0 or Apache 2.0, treated as CC-BY 4.0), converted
 * to ONNX by Xenova and, for the two Hebrew ones, by a community uploader (decisions 0012 and 0016).
 */
internal const val TRANSLATION_CREDITS =
    "Translation uses OPUS-MT models by Helsinki-NLP (University of Helsinki), licensed CC-BY 4.0, " +
        "converted to ONNX by Xenova and, for the Hebrew models, by R4kSo1997. Changes: int8 quantization and conversion only."

internal const val READING_CREDITS =
    "Text recognition uses PP-OCRv6 and PP-OCRv5 by PaddlePaddle and Tesseract (both Apache-2.0)."

/** A titled group of settings on a page. */
@Composable
internal fun SettingsBlock(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

internal fun nameOf(theme: ThemeMode): StringResource =
    when (theme) {
        ThemeMode.System -> Res.string.theme_system
        ThemeMode.Light -> Res.string.theme_light
        ThemeMode.Dark -> Res.string.theme_dark
    }

/**
 * The app's own language, the theme, and the languages the app starts with; changing one of these also chooses it on the
 * Home screen.
 */
@Composable
internal fun GeneralSettings(state: AppState, controller: AppController) {
    SettingsBlock(stringResource(Res.string.app_language_title)) {
        val chosen = appLanguageOf(state.settings.appLanguage)
        for (language in APP_LANGUAGES) {
            RadioOption(language.ownName, selected = language == chosen, onSelect = { controller.setAppLanguage(language.code) })
        }
    }
    SettingsBlock(stringResource(Res.string.theme_title)) {
        for (mode in ThemeMode.entries) {
            RadioOption(stringResource(nameOf(mode)), selected = state.settings.theme == mode, onSelect = { controller.setTheme(mode) })
        }
    }
    SettingsBlock(stringResource(Res.string.start_languages_title)) {
        Text(stringResource(Res.string.start_text_language), style = MaterialTheme.typography.bodySmall)
        LanguageDropdown(
            selected = state.settings.defaultLanguage,
            state = state,
            enabled = true,
            onSelected = controller::setDefaultLanguage,
        )
        if (state.targets.isNotEmpty()) {
            Text(stringResource(Res.string.start_translate_into), style = MaterialTheme.typography.bodySmall)
            TargetDropdown(
                selected = state.settings.defaultTarget,
                source = null,
                state = state,
                enabled = true,
                onSelected = controller::setDefaultTarget,
            )
        }
        Text(stringResource(Res.string.start_languages_note), style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The version, the license and the credits: the CC-BY 4.0 attribution of the translation models (when the models can
 * translate at all; the README has the same words), and those of the speech (when the app takes audio) and reading models.
 */
@Composable
internal fun AboutSettings(state: AppState, version: String) {
    SettingsBlock("GlyphDraft $version") {
        Text(ABOUT_APP)
        // Selectable, so the address can be copied into a browser.
        SelectionContainer { Text(APP_LICENSE, style = MaterialTheme.typography.bodySmall) }
    }
    SettingsBlock("Credits") {
        if (state.targets.isNotEmpty()) {
            Text(TRANSLATION_CREDITS)
        }
        if (state.offersAudio) {
            Text(SPEECH_CREDITS)
        }
        Text(READING_CREDITS)
    }
}
