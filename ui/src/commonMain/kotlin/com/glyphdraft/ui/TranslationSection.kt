package com.glyphdraft.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import com.glyphdraft.core.Translation
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.translation_other_target_hint
import com.glyphdraft.ui.resources.translation_outdated_hint
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.stringResource

private const val OUTDATED_ALPHA = 0.6f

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
@Composable
internal fun changeHint(state: AppState, translation: Translation): String? {
    val target = state.target
    return when {
        state.session.isOutdated -> stringResource(Res.string.translation_outdated_hint)
        target != null && target != translation.to ->
            stringResource(Res.string.translation_other_target_hint, target.displayName, translation.to.displayName)
        else -> null
    }
}
