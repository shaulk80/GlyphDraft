package com.glyphdraft.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

private const val LINE_SEPARATOR = ' '

/**
 * Compose 1.12.2 on the desktop places the letters of a right-to-left line that ends in a line feed about a letter to
 * the right of where it draws them, so the mouse selected other letters than it was dragged over (M4 hand test, finding
 * 5). A line separator (U+2028) breaks the line without that fault. It takes the place of one character, so every
 * position in the drawn text is the same position in the text.
 */
internal actual val drawnLineBreaks: VisualTransformation =
    VisualTransformation { text ->
        TransformedText(AnnotatedString(text.text.replace('\n', LINE_SEPARATOR)), OffsetMapping.Identity)
    }
