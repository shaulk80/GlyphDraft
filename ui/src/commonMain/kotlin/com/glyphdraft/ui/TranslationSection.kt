package com.glyphdraft.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import com.glyphdraft.core.Language
import com.glyphdraft.core.Translation
import com.glyphdraft.ui.state.AppState

internal const val EXPERIMENTAL_HINT =
    "Experimental: this translation is of lower quality or has not been checked well. Read it before you rely on it."

internal const val NOT_TRANSLATED_HINT =
    "The text was not translated because it looks wrong. Check it, or press Translate to translate it anyway."

internal const val OUTDATED_HINT = "Outdated: the text has changed since this translation was made."

internal const val RECOGNIZE_AND_TRANSLATE_LABEL = "Recognize + translate"

internal const val TRANSLATE_LABEL = "Translate"

internal const val TRANSLATE_AGAIN_LABEL = "Translate again"

internal const val COPY_TRANSLATION_LABEL = "Copy translation"

private const val OUTDATED_ALPHA = 0.6f

internal fun otherTargetHint(target: Language, translation: Translation): String =
    "${target.displayName} is chosen now; this translation is in ${translation.to.displayName}."

/** True when the translation that was asked for was not made, because the text looks wrong. */
internal val AppState.leftUntranslated: Boolean
    get() {
        val untranslated = session.translation == null || session.isOutdated
        return session.result?.lowQuality == true && translatesAfter && target != null && untranslated
    }

/** A translation that is [outdated] is paler. */
@Composable
internal fun TranslatedWords(text: String, outdated: Boolean) {
    ReadOnlyText(text, LocalContentColor.current.copy(alpha = if (outdated) OUTDATED_ALPHA else 1f))
}

/** What has changed since [translation] was made: the text, or else the language to translate into. */
internal fun changeHint(state: AppState, translation: Translation): String? {
    val target = state.target
    return when {
        state.session.isOutdated -> OUTDATED_HINT
        target != null && target != translation.to -> otherTargetHint(target, translation)
        else -> null
    }
}
