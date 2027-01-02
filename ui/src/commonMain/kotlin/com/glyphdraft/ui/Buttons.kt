package com.glyphdraft.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal val ButtonShape = RoundedCornerShape(8.dp)

private val IconSize = 19.dp
private val RoundButtonSize = 56.dp
private val RoundIconSize = 26.dp
private val ButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
private val SmallPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

/** A step of the work: pale teal with a thin border, the same everywhere in the app. */
@Composable
internal fun MainButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icons: List<ImageVector> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer),
        border = BorderStroke(1.dp, if (enabled) colors.outline else colors.outlineVariant),
        contentPadding = ButtonPadding,
    ) {
        Labelled(label, icons)
    }
}

/** Anything that is not a step of the work. It takes the colour of what it lies on, also on a hint. */
@Composable
internal fun OutlinedAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
        contentPadding = ButtonPadding,
    ) {
        Labelled(label, listOfNotNull(icon))
    }
}

/** A button without a border, for the head of a pane. [description] says more to a screen reader where the [label] shows twice. */
@Composable
internal fun TextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    description: String? = null,
) {
    TextButton(
        onClick = onClick,
        modifier = if (description == null) Modifier else Modifier.semantics { contentDescription = description },
        enabled = enabled,
        shape = ButtonShape,
        contentPadding = SmallPadding,
    ) {
        Labelled(label, listOfNotNull(icon))
    }
}

/** A round button with a sign only; its [label] is for a screen reader, and [tip] shows while the mouse is over it. */
@Composable
internal fun RoundAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    ink: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    enabled: Boolean = true,
    tip: String = label,
) {
    val colors = MaterialTheme.colorScheme
    Tip(tip) {
        OutlinedIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(RoundButtonSize),
            shape = CircleShape,
            colors = IconButtonDefaults.outlinedIconButtonColors(colors.secondaryContainer, ink),
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(RoundIconSize))
        }
    }
}

/** One of a few choices beside each other; the chosen one looks like a main button. */
@Composable
internal fun ChoiceChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    val edge = MaterialTheme.colorScheme.outline
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(IconSize)) } },
        border = FilterChipDefaults.filterChipBorder(enabled, selected, borderColor = edge, selectedBorderColor = edge, selectedBorderWidth = 1.dp),
    )
}

/** Says [text] while the mouse is over [button], or while a finger holds it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Tip(text: String, button: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(text, style = LocalTextStyle.current.byFirstLetter) } },
        state = rememberTooltipState(),
        focusable = false,
        content = button,
    )
}

@Composable
private fun RowScope.Labelled(label: String, icons: List<ImageVector>) {
    for (icon in icons) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
        Spacer(Modifier.width(6.dp))
    }
    Text(label)
}
