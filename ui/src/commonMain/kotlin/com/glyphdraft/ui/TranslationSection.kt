package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Language
import com.glyphdraft.core.Translation
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.routeInfo

internal const val EXPERIMENTAL_HINT =
    "Experimental: this translation is of lower quality or has not been checked well. Read it before you rely on it."

internal const val NOT_TRANSLATED_HINT =
    "The text was not translated because it looks wrong. Check it, or press Translate to translate it anyway."

internal const val OUTDATED_HINT = "Outdated: the text has changed since this translation was made."

internal const val TRANSLATE_LABEL = "Translate"

internal const val TRANSLATE_AGAIN_LABEL = "Translate again"

internal const val COPY_TRANSLATION_LABEL = "Copy translation"

internal const val SAVE_TRANSLATION_LABEL = "Save translation as…"

private const val OUTDATED_ALPHA = 0.6f

internal fun otherTargetHint(target: Language, translation: Translation): String =
    "${target.displayName} is chosen now; this translation is in ${translation.to.displayName}."

/** Choose the target, translate (also again, after a change), see the progress and cancel a running translation. */
@Composable
internal fun TranslationControls(state: AppState, controller: AppController) {
    if (state.targets.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Translate into", style = MaterialTheme.typography.titleMedium)
        TargetDropdown(
            selected = state.target,
            source = state.textLanguage,
            state = state,
            enabled = !state.busy,
            onSelected = controller::selectTarget,
        )
        if (state.activity == Activity.Translating) {
            TranslatingRow(state, controller)
        } else {
            TranslateRow(state, controller)
        }
    }
}

@Composable
private fun TranslatingRow(state: AppState, controller: AppController) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Text(translatingLine(state.chosenTranslator))
        OutlinedButton(onClick = controller::cancelRecognition) { Text("Cancel") }
    }
}

@Composable
private fun TranslateRow(state: AppState, controller: AppController) {
    val session = state.session
    Button(onClick = controller::translate, enabled = state.canTranslate) {
        Text(if (session.isOutdated) TRANSLATE_AGAIN_LABEL else TRANSLATE_LABEL)
    }
    val untranslated = session.translation == null || session.isOutdated
    if (session.result?.lowQuality == true && state.translatesAfter && state.target != null && untranslated) {
        Text(NOT_TRANSLATED_HINT, style = MaterialTheme.typography.bodySmall)
    }
}

/** The translation with the route it took and what to know before relying on it. Shows nothing while there is none. */
@Composable
internal fun TranslationOutput(state: AppState, controller: AppController) {
    val translation = state.session.translation ?: return
    val info = state.routeInfo(translation.from, translation.to)
    val outdated = state.session.isOutdated
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(routeLine(translation, info?.viaPhrase), style = MaterialTheme.typography.titleMedium)
        Text(translationStepLine(state), style = MaterialTheme.typography.bodyMedium)
        if (state.activity != Activity.Translating) {
            changeHint(state, translation)?.let { HintCard(it) }
        }
        if (info?.experimental == true) {
            HintCard(EXPERIMENTAL_HINT)
        }
        TextSurface { ReadOnlyText(translation.text, LocalContentColor.current.copy(alpha = if (outdated) OUTDATED_ALPHA else 1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CopyButton(COPY_TRANSLATION_LABEL, translation.text, controller)
            OutlinedButton(onClick = controller::saveTranslation, enabled = !state.busy) { Text(SAVE_TRANSLATION_LABEL) }
        }
    }
}

/** What has changed since [translation] was made: the text, or else the language to translate into. */
private fun changeHint(state: AppState, translation: Translation): String? {
    val target = state.target
    return when {
        state.session.isOutdated -> OUTDATED_HINT
        target != null && target != translation.to -> otherTargetHint(target, translation)
        else -> null
    }
}

private fun routeLine(translation: Translation, viaPhrase: String?): String {
    val pair = "${translation.from.displayName} to ${translation.to.displayName}"
    if (viaPhrase == null) {
        return "Translated from $pair"
    }

    return "Translated from $pair, $viaPhrase"
}
