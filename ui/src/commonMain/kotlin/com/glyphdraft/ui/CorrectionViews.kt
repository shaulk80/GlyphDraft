package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.as_written
import com.glyphdraft.ui.resources.corrected
import com.glyphdraft.ui.resources.corrected_note
import com.glyphdraft.ui.resources.correction_note
import com.glyphdraft.ui.resources.correction_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.TextVariant
import org.jetbrains.compose.resources.stringResource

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
            Text(stringResource(Res.string.correction_title), modifier = Modifier.padding(start = 12.dp))
        }
        Text(stringResource(Res.string.correction_note), style = MaterialTheme.typography.bodySmall)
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
        is Outcome.Failure -> HintCard(textOf(corrected.problem))
        is Outcome.Success -> TextChoice(state, controller)
    }
}

@Composable
private fun TextChoice(state: AppState, controller: AppController) {
    val asWritten = state.session.read?.variant == TextVariant.AsWritten
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(
                stringResource(Res.string.as_written),
                selected = asWritten,
                enabled = !state.busy,
                onClick = { controller.showAsWritten(true) },
            )
            ChoiceChip(
                stringResource(Res.string.corrected),
                selected = !asWritten,
                enabled = !state.busy,
                onClick = { controller.showAsWritten(false) },
            )
        }
        Text(stringResource(Res.string.corrected_note), style = MaterialTheme.typography.bodySmall)
    }
}
