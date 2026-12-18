package com.glyphdraft.ui.studio

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.input.pointer.PointerIcon

/** The mouse pointer over a divider that moves along [orientation]. */
internal expect fun resizePointer(orientation: Orientation): PointerIcon
