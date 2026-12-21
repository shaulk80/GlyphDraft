package com.glyphdraft.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/** The smallest window in which the four panes can be used. */
internal val leastWindowSize = Dimension(940, 600)

/** The size of a window that was never anything but maximized. */
private val FirstSize = DpSize(1200.dp, 800.dp)

/** While a window is maximized or minimized, its place changes before its state says so. */
private val SettleTime = 300.milliseconds

/** The [state] of the window, and its place, which is kept for the next start. */
class PlacedWindow(private val store: WindowPlaceStore, start: WindowPlace) {
    val state: WindowState =
        WindowState(
            placement = if (start.maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = start.bounds?.let { WindowPosition(it.x.dp, it.y.dp) } ?: WindowPosition.PlatformDefault,
            size = start.bounds?.let { DpSize(it.width.dp, it.height.dp) } ?: FirstSize,
        )

    /** The last place that was neither maximized nor minimized. */
    private var bounds: Rectangle? = start.bounds

    suspend fun follow() {
        snapshotFlow { boundsNow() }.collectLatest { now ->
            if (now != null) {
                delay(SettleTime)
                bounds = now
            }
        }
    }

    /** A failure is in the log; the window then opens where it did this time. */
    fun save() {
        store.save(WindowPlace(state.placement == WindowPlacement.Maximized, boundsNow() ?: bounds))
    }

    private fun boundsNow(): Rectangle? {
        val position = state.position
        if (state.placement != WindowPlacement.Floating || state.isMinimized || !position.isSpecified) {
            return null
        }

        return Rectangle(
            position.x.value.roundToInt(),
            position.y.value.roundToInt(),
            state.size.width.value.roundToInt(),
            state.size.height.value.roundToInt(),
        )
    }
}

/** The window as it was left, maximized on the first start. */
@Composable
fun rememberPlacedWindow(store: WindowPlaceStore): PlacedWindow {
    val placed =
        remember(store) {
            val left = store.load() ?: WindowPlace(maximized = true, bounds = null)
            PlacedWindow(store, left.on(screens(), leastWindowSize))
        }
    LaunchedEffect(placed) { placed.follow() }
    return placed
}

/** The places of the monitors, the main one first. */
private fun screens(): List<Rectangle> {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val main = environment.defaultScreenDevice
    val others = environment.screenDevices.filter { it != main }
    return (listOf(main) + others).map { it.defaultConfiguration.bounds }
}
