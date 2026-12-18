package com.glyphdraft.ui.studio

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.input.pointer.PointerIcon

/** The phone has no panes to resize. */
internal actual fun resizePointer(orientation: Orientation): PointerIcon = PointerIcon.Default
