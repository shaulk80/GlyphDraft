package com.glyphdraft.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.isRightToLeft

private val DividerWidth = 10.dp
private val GripLength = 36.dp
private val GripWidth = 4.dp

private const val KEY_STEP = 0.02f
private const val LARGEST_SHARE = 0.75f

/** The part of the place that the first of two panes takes; [least] keeps it wide or high enough to be used. */
internal class SplitShare(start: Float, private val least: Float) {
    var value by mutableFloatStateOf(start)
        private set

    val range: ClosedFloatingPointRange<Float> get() = least..LARGEST_SHARE

    fun moveTo(share: Float) {
        value = share.coerceIn(range)
    }
}

/** Two panes beside each other ([Orientation.Horizontal]) or one above the other, with a divider to drag between them. */
@Composable
internal fun SplitPanes(
    orientation: Orientation,
    share: SplitShare,
    dividerDescription: String,
    modifier: Modifier = Modifier,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    var length by remember { mutableIntStateOf(0) }
    if (orientation == Orientation.Horizontal) {
        Row(modifier.onSizeChanged { length = it.width }) {
            first(Modifier.weight(share.value).fillMaxHeight())
            Divider(orientation, share, dividerDescription, Modifier.width(DividerWidth).fillMaxHeight()) { length }
            second(Modifier.weight(1f - share.value).fillMaxHeight())
        }
    } else {
        Column(modifier.onSizeChanged { length = it.height }) {
            first(Modifier.weight(share.value).fillMaxWidth())
            Divider(orientation, share, dividerDescription, Modifier.height(DividerWidth).fillMaxWidth()) { length }
            second(Modifier.weight(1f - share.value).fillMaxWidth())
        }
    }
}

/** Follows the mouse, and the arrow keys while it has the focus. */
@Composable
private fun Divider(orientation: Orientation, share: SplitShare, description: String, modifier: Modifier, length: () -> Int) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val dragged by interactions.collectIsDraggedAsState()
    // The first pane is the right one in a right-to-left language, so it grows when the divider goes left.
    val reversed = orientation == Orientation.Horizontal && isRightToLeft()
    val drag =
        rememberDraggableState { delta ->
            if (length() > 0) {
                share.moveTo(share.value + delta / length())
            }
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(share.value, share.range)
                    setProgress { target ->
                        share.moveTo(target)
                        true
                    }
                }.pointerHoverIcon(resizePointer(orientation))
                .hoverable(interactions)
                .draggable(drag, orientation, interactionSource = interactions, startDragImmediately = true, reverseDirection = reversed)
                .onKeyEvent { moveWithKeys(it, orientation, share, reversed) }
                .focusable(interactionSource = interactions),
    ) {
        val lit = hovered || focused || dragged
        val colors = MaterialTheme.colorScheme
        val grip = if (orientation == Orientation.Horizontal) Modifier.size(GripWidth, GripLength) else Modifier.size(GripLength, GripWidth)
        Box(grip.background(if (lit) colors.primary else colors.outline, CircleShape))
    }
}

private fun moveWithKeys(event: KeyEvent, orientation: Orientation, share: SplitShare, reversed: Boolean): Boolean {
    val (back, forth) = if (orientation == Orientation.Horizontal) Key.DirectionLeft to Key.DirectionRight else Key.DirectionUp to Key.DirectionDown
    val step =
        when (event.key) {
            back -> -KEY_STEP
            forth -> KEY_STEP
            else -> return false
        }
    if (event.type == KeyEventType.KeyDown) {
        share.moveTo(share.value + if (reversed) -step else step)
    }
    return true
}
