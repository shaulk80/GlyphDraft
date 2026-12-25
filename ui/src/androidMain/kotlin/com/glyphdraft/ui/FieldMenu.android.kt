package com.glyphdraft.ui

import androidx.compose.runtime.Composable

/** Android draws the menu over a selected text itself, in the language of the system. */
@Composable
internal actual fun FieldMenuInAppLanguage(content: @Composable () -> Unit) = content()
