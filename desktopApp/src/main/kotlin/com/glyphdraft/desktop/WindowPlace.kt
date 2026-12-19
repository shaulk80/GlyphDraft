package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.settings.PropertiesFile
import java.awt.Dimension
import java.awt.Rectangle
import java.nio.file.Path
import java.util.Properties

/** The part of the title bar that has to be on a screen, so that the window can be dragged with the mouse. */
private const val TITLE_HEIGHT = 32
private const val LEAST_TITLE_WIDTH = 120
private const val LEAST_TITLE_HEIGHT = 16

/**
 * How the window was left. [bounds] is its place and size when it is not maximized; null when it was maximized all the
 * time, so that it has none of its own.
 */
data class WindowPlace(val maximized: Boolean, val bounds: Rectangle?) {
    /**
     * The same on the [screens] of now, the main one first. Bounds that no screen shows the title of, as after a monitor
     * was unplugged, go to the middle of the main one. The window is no larger than its screen, and else no smaller than
     * [least].
     */
    fun on(screens: List<Rectangle>, least: Dimension): WindowPlace {
        val main = screens.firstOrNull()
        if (bounds == null || main == null) {
            return this
        }

        val screen = screens.firstOrNull { showsTitle(it, bounds) }
        val size = fitted(bounds.size, screen ?: main, least)
        val corner = if (screen == null) Rectangle(main.centeredX(size), main.centeredY(size), 0, 0) else bounds
        return copy(bounds = Rectangle(corner.x, corner.y, size.width, size.height))
    }

    private fun showsTitle(screen: Rectangle, window: Rectangle): Boolean {
        val shown = screen.intersection(Rectangle(window.x, window.y, window.width, TITLE_HEIGHT))
        return shown.width >= LEAST_TITLE_WIDTH && shown.height >= LEAST_TITLE_HEIGHT
    }

    private fun fitted(size: Dimension, screen: Rectangle, least: Dimension) =
        Dimension(
            minOf(maxOf(size.width, least.width), screen.width),
            minOf(maxOf(size.height, least.height), screen.height),
        )

    private fun Rectangle.centeredX(size: Dimension) = x + (width - size.width) / 2

    private fun Rectangle.centeredY(size: Dimension) = y + (height - size.height) / 2
}

/** Keeps the place of the window in a small file of the data folder. */
class WindowPlaceStore(private val file: Path, private val log: FileLog) {
    private val properties = PropertiesFile(file)

    /** Null when there is none yet, or it cannot be read. */
    fun load(): WindowPlace? =
        when (val read = properties.read()) {
            is Outcome.Failure -> {
                report(read)
                null
            }
            is Outcome.Success -> parse(read.value)
        }

    fun save(place: WindowPlace): Outcome<Unit> {
        val stored = Properties()
        stored.setProperty(MAXIMIZED, place.maximized.toString())
        place.bounds?.let {
            val numbers = listOf(it.x, it.y, it.width, it.height)
            stored.setProperty(BOUNDS, numbers.joinToString(SEPARATOR))
        }
        val written = properties.write(stored)
        if (written is Outcome.Failure) {
            report(written)
        }
        return written
    }

    private fun parse(stored: Properties): WindowPlace? {
        val maximized = stored.getProperty(MAXIMIZED)?.trim()?.toBooleanStrictOrNull() ?: return null
        return WindowPlace(maximized, stored.getProperty(BOUNDS)?.let(::parseBounds))
    }

    private fun parseBounds(stored: String): Rectangle? {
        val numbers = stored.split(SEPARATOR).mapNotNull { it.trim().toIntOrNull() }
        if (numbers.size != BOUNDS_NUMBERS) {
            return null
        }

        val (x, y, width, height) = numbers
        return Rectangle(x, y, width, height)
    }

    private fun report(failure: Outcome.Failure) {
        val message = "${failure.message} (the place of the window, $file)"
        val cause = failure.cause
        if (cause == null) {
            log.info(message)
        } else {
            log.error(message, cause)
        }
    }

    private companion object {
        const val MAXIMIZED = "maximized"

        /** x, y, width, height. */
        const val BOUNDS = "bounds"
        const val BOUNDS_NUMBERS = 4
        const val SEPARATOR = ","
    }
}
