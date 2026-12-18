package com.glyphdraft.ui.studio

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.Cursor

private val sideways = PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
private val upAndDown = PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR))

internal actual fun resizePointer(orientation: Orientation): PointerIcon =
    if (orientation == Orientation.Horizontal) sideways else upAndDown
