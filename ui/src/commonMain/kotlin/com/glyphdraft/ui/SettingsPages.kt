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
import com.glyphdraft.ui.resources.about_license
import com.glyphdraft.ui.resources.about_note
import com.glyphdraft.ui.resources.app_language_title
import com.glyphdraft.ui.resources.credits_reading
import com.glyphdraft.ui.resources.credits_speech
import com.glyphdraft.ui.resources.credits_title
import com.glyphdraft.ui.resources.credits_translation
import com.glyphdraft.ui.resources.language_of_text
import com.glyphdraft.ui.resources.start_languages_note
import com.glyphdraft.ui.resources.start_languages_title
import com.glyphdraft.ui.resources.theme_dark
import com.glyphdraft.ui.resources.theme_light
import com.glyphdraft.ui.resources.theme_system
import com.glyphdraft.ui.resources.theme_title
import com.glyphdraft.ui.resources.translate_into
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where the code of the app is; the same in every language. */
internal const val SOURCE_ADDRESS = "github.com/shaulk80/GlyphDraft"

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
        Text(stringResource(Res.string.language_of_text), style = MaterialTheme.typography.bodySmall)
        LanguageDropdown(
            selected = state.settings.defaultLanguage,
            state = state,
            enabled = true,
            onSelected = controller::setDefaultLanguage,
        )
        if (state.targets.isNotEmpty()) {
            Text(stringResource(Res.string.translate_into), style = MaterialTheme.typography.bodySmall)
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
 *
 * Translation models are OPUS-MT models by the Helsinki-NLP group (CC-BY 4.0 or Apache 2.0, treated as CC-BY 4.0), converted
 * to ONNX by Xenova and, for the two Hebrew ones, by a community uploader (decisions 0012 and 0016). Whisper is OpenAI's,
 * under the MIT license; the ONNX conversions are Xenova's (decision 0032).
 */
@Composable
internal fun AboutSettings(state: AppState, version: String) {
    SettingsBlock("GlyphDraft $version") {
        Text(stringResource(Res.string.about_note))
        // Selectable, so the address can be copied into a browser.
        SelectionContainer {
            Text(stringResource(Res.string.about_license, SOURCE_ADDRESS), style = MaterialTheme.typography.bodySmall)
        }
    }
    SettingsBlock(stringResource(Res.string.credits_title)) {
        if (state.targets.isNotEmpty()) {
            Text(stringResource(Res.string.credits_translation))
        }
        if (state.offersAudio) {
            Text(stringResource(Res.string.credits_speech))
        }
        Text(stringResource(Res.string.credits_reading))
    }
}
