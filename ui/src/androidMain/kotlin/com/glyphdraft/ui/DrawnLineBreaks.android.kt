package com.glyphdraft.ui

import androidx.compose.ui.text.input.VisualTransformation

/** Line feeds are drawn as they are: the fault that the desktop works around belongs to its own text layout. */
internal actual val drawnLineBreaks: VisualTransformation = VisualTransformation.None
