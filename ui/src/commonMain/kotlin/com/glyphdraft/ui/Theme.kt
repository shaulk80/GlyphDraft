package com.glyphdraft.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.glyphdraft.core.ThemeMode

/** Resolves the user's theme choice; "System" follows the operating system. */
@Composable
fun isDarkTheme(mode: ThemeMode): Boolean =
    when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

/** The colours of the M11 mock-up, taken from the app icon: teal 0F4C5C and amber FFC857. */
private class Palette(
    /** What the panes lie on. */
    val ground: Color,
    val pane: Color,
    /** Not the colour of the ground: Material finds the ink of a surface by its colour, and takes the soft ink for the ground. */
    val card: Color,
    val ink: Color,
    val softInk: Color,
    val line: Color,
    val edge: Color,
    val main: Color,
    val onMain: Color,
    /** The main buttons, and whatever is chosen. */
    val tone: Color,
    val onTone: Color,
    val hint: Color,
    val onHint: Color,
) {
    val warning = Color(0xFFFFC857)
    val onWarning = Color(0xFF2C2000)
}

private val lightPalette =
    Palette(
        ground = Color(0xFFE6ECED),
        pane = Color(0xFFFFFFFF),
        card = Color(0xFFEDF2F3),
        ink = Color(0xFF152226),
        softInk = Color(0xFF4C5F65),
        line = Color(0xFFBCCACD),
        edge = Color(0xFF9FB0B4),
        main = Color(0xFF0F4C5C),
        onMain = Color(0xFFFFFFFF),
        tone = Color(0xFFCFE3E7),
        onTone = Color(0xFF0B3642),
        hint = Color(0xFFFFEDC2),
        onHint = Color(0xFF3D2C00),
    )

private val darkPalette =
    Palette(
        ground = Color(0xFF0D1719),
        pane = Color(0xFF172427),
        card = Color(0xFF203136),
        ink = Color(0xFFE2EBED),
        softInk = Color(0xFFA5B8BD),
        line = Color(0xFF3A4D52),
        edge = Color(0xFF5C7278),
        main = Color(0xFF8FD0E0),
        onMain = Color(0xFF0B3642),
        tone = Color(0xFF24434B),
        onTone = Color(0xFFD3EBF0),
        hint = Color(0xFF45360F),
        onHint = Color(0xFFFFE9B8),
    )

/** [surfaceVariant][androidx.compose.material3.ColorScheme.surfaceVariant] is the ground, and tertiary the warning. */
@Composable
fun GlyphDraftTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) darkPalette else lightPalette
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colors =
        base.copy(
            primary = palette.main,
            onPrimary = palette.onMain,
            primaryContainer = palette.tone,
            onPrimaryContainer = palette.onTone,
            secondary = palette.softInk,
            onSecondary = palette.pane,
            secondaryContainer = palette.tone,
            onSecondaryContainer = palette.onTone,
            tertiary = palette.warning,
            onTertiary = palette.onWarning,
            tertiaryContainer = palette.hint,
            onTertiaryContainer = palette.onHint,
            background = palette.pane,
            onBackground = palette.ink,
            surface = palette.pane,
            onSurface = palette.ink,
            surfaceVariant = palette.ground,
            onSurfaceVariant = palette.softInk,
            surfaceTint = palette.main,
            surfaceContainerLowest = palette.pane,
            surfaceContainerLow = palette.pane,
            surfaceContainer = palette.pane,
            surfaceContainerHigh = palette.pane,
            surfaceContainerHighest = palette.card,
            outline = palette.edge,
            outlineVariant = palette.line,
        )
    MaterialTheme(colorScheme = colors, content = content)
}
