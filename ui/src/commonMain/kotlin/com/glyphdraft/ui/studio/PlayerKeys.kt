package com.glyphdraft.ui.studio

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.BACK_LABEL
import com.glyphdraft.ui.FORWARD_LABEL
import com.glyphdraft.ui.PLAY_ITEM
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.SoundStep

/** A key that works while the audio player, or a part of it, has the focus. It [repeats] while it is held, or runs once. */
internal class PlayerKey(val label: String, val shortcut: Shortcut, private val repeats: Boolean, private val action: (SoundState) -> Unit) {
    /** True when the [event] is of this key, so that no button or slider may use it as well. */
    fun run(event: KeyEvent, sound: SoundState): Boolean {
        if (!shortcut.isPressed(event)) {
            return false
        }

        // A held key sends "down" again and again, and "up" once.
        val moment = if (repeats) KeyEventType.KeyDown else KeyEventType.KeyUp
        if (event.type == moment) {
            action(sound)
        }
        return true
    }
}

internal val PlayerKeys =
    listOf(
        PlayerKey(PLAY_ITEM, Shortcut(Key.Spacebar, "Space"), repeats = false) { it.playOrPause() },
        PlayerKey(BACK_LABEL, Shortcut(Key.DirectionLeft, "Left"), repeats = true) { it.moveBy(-SoundStep) },
        PlayerKey(FORWARD_LABEL, Shortcut(Key.DirectionRight, "Right"), repeats = true) { it.moveBy(SoundStep) },
    )

/**
 * Lets the [PlayerKeys] work on [sound] whatever part of the player was used last. A click beside the buttons gives the
 * player the focus too; it then has a frame of the given [shape].
 */
@Composable
internal fun Modifier.playedWithKeys(sound: SoundState, shape: Shape): Modifier {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf<FocusState?>(null) }
    val frame = if (focused?.isFocused == true) MaterialTheme.colorScheme.primary else Color.Transparent
    return onPreviewKeyEvent { event -> PlayerKeys.any { it.run(event, sound) } }
        .focusRequester(focus)
        .onFocusChanged { focused = it }
        .border(1.dp, frame, shape)
        .focusable()
        .pointerInput(focus) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (focused?.hasFocus != true) {
                    focus.requestFocus()
                }
            }
        }
}
