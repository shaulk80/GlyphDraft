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
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.SoundStep
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.key_left
import com.glyphdraft.ui.resources.key_right
import com.glyphdraft.ui.resources.key_space
import com.glyphdraft.ui.resources.play_or_pause
import com.glyphdraft.ui.resources.player_back
import com.glyphdraft.ui.resources.player_forward
import org.jetbrains.compose.resources.StringResource

/**
 * A [key] that works while the audio player, or a part of it, has the focus. It [repeats] while it is held, or runs once.
 * [label] says what it does. These keys have words for their names ([keyName]), so they are in the app's language.
 */
internal class PlayerKey(
    val label: StringResource,
    val keyName: StringResource,
    key: Key,
    private val repeats: Boolean,
    private val action: (SoundState) -> Unit,
) {
    private val shortcut = Shortcut(key)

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
        PlayerKey(Res.string.play_or_pause, Res.string.key_space, Key.Spacebar, repeats = false) { it.playOrPause() },
        PlayerKey(Res.string.player_back, Res.string.key_left, Key.DirectionLeft, repeats = true) { it.moveBy(-SoundStep) },
        PlayerKey(Res.string.player_forward, Res.string.key_right, Key.DirectionRight, repeats = true) { it.moveBy(SoundStep) },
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
