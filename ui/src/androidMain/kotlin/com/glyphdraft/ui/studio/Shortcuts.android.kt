package com.glyphdraft.ui.studio

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key

/** Android reports keys by their place. */
internal actual fun KeyEvent.keyByPlace(): Key = key
