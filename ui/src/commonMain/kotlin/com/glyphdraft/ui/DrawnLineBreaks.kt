package com.glyphdraft.ui

import androidx.compose.ui.text.input.VisualTransformation

/** How the line breaks of a text field are drawn. The text itself, which is selected and copied, keeps its line feeds. */
internal expect val drawnLineBreaks: VisualTransformation
