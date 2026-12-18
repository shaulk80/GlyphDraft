package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.TextVariant

internal const val CORRECTION_LABEL = "Correct the writer's mistakes"

internal const val CORRECTION_SETTING_NOTE =
    "The reader then also sends the text with spelling and grammar mistakes corrected, which takes longer and costs more. " +
        "A correction can be wrong, and the text as written may already have some mistakes fixed."

internal const val AS_WRITTEN_LABEL = "As written"

internal const val CORRECTED_LABEL = "Corrected"

internal const val CORRECTION_RESULT_NOTE =
    "A correction can be wrong: compare the two. Editing, translating, copying and saving use the text you see."

/** The setting that asks an online reader for a corrected text, too. */
@Composable
internal fun CorrectionSetting(state: AppState, controller: AppController) {
    val on = state.settings.correctMistakes
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.toggleable(value = on, role = Role.Switch, onValueChange = controller::setCorrection),
        ) {
            Switch(checked = on, onCheckedChange = null)
            Text(CORRECTION_LABEL, modifier = Modifier.padding(start = 12.dp))
        }
        Text(CORRECTION_SETTING_NOTE, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Above the text of a result that was asked to be corrected: the choice between the two texts, or why there is only the
 * text as written. Shows nothing when no correction was asked for.
 */
@Composable
internal fun CorrectionHeader(state: AppState, controller: AppController) {
    when (val corrected = state.session.result?.corrected) {
        null -> Unit
        is Outcome.Failure -> HintCard(corrected.message)
        is Outcome.Success -> TextChoice(state, controller)
    }
}

@Composable
private fun TextChoice(state: AppState, controller: AppController) {
    val asWritten = state.session.read?.variant == TextVariant.AsWritten
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = asWritten,
                onClick = { controller.showAsWritten(true) },
                enabled = !state.busy,
                label = { Text(AS_WRITTEN_LABEL) },
            )
            FilterChip(
                selected = !asWritten,
                onClick = { controller.showAsWritten(false) },
                enabled = !state.busy,
                label = { Text(CORRECTED_LABEL) },
            )
        }
        Text(CORRECTION_RESULT_NOTE, style = MaterialTheme.typography.bodySmall)
    }
}
