package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import java.awt.Dimension
import java.awt.Rectangle
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowPlaceTest {
    private val dir = Files.createTempDirectory("glyphdraft-window")
    private val file = dir.resolve("window.properties")
    private val store = WindowPlaceStore(file, FileLog(dir.resolve("logs").resolve("glyphdraft.log")))
    private val main = Rectangle(0, 0, 1920, 1080)
    private val left = Rectangle(-1280, 0, 1280, 1024)
    private val least = Dimension(940, 600)

    @Test
    fun whatWasSavedIsLoaded() {
        val places =
            listOf(
                WindowPlace(maximized = true, bounds = null),
                WindowPlace(maximized = true, bounds = Rectangle(10, 20, 1200, 800)),
                WindowPlace(maximized = false, bounds = Rectangle(-1270, -5, 1000, 700)),
            )

        for (place in places) {
            assertEquals(Outcome.Success(Unit), store.save(place))
            assertEquals(place, store.load())
        }
    }

    @Test
    fun aMissingOrDamagedFileIsNoPlace() {
        assertNull(store.load())

        // what the file holds, what is read
        val cases =
            listOf(
                "" to null,
                "maximized=perhaps" to null,
                "bounds=1,2,3,4" to null,
                "maximized=false\nbounds=1,2,3" to WindowPlace(maximized = false, bounds = null),
                "maximized=true\nbounds=a,2,3,4" to WindowPlace(maximized = true, bounds = null),
                "maximized=true\nbounds= 1, 2, 3, 4 " to WindowPlace(maximized = true, bounds = Rectangle(1, 2, 3, 4)),
                "maximized=\\u00zz" to null,
            )
        for ((content, expected) in cases) {
            Files.writeString(file, content)

            assertEquals(expected, store.load(), content)
        }
    }

    @Test
    fun theWindowOpensWhereItCanBeSeen() {
        val inTheMiddle = Rectangle(360, 140, 1200, 800)
        // the bounds that were kept, the monitors of now, the bounds it opens with
        val cases =
            listOf(
                Triple(Rectangle(100, 50, 1200, 800), listOf(main), Rectangle(100, 50, 1200, 800)),
                Triple(Rectangle(-1200, 50, 1200, 800), listOf(main, left), Rectangle(-1200, 50, 1200, 800)),
                // The monitor is gone.
                Triple(Rectangle(-1200, 50, 1200, 800), listOf(main), inTheMiddle),
                // Only a corner, or only what is below the title, would show.
                Triple(Rectangle(1900, 50, 1200, 800), listOf(main), inTheMiddle),
                Triple(Rectangle(100, -200, 1200, 800), listOf(main), inTheMiddle),
                // Half of it shows, with a title to drag.
                Triple(Rectangle(1300, 50, 1200, 800), listOf(main), Rectangle(1300, 50, 1200, 800)),
                // A smaller monitor, and a size that the panes do not fit in.
                Triple(Rectangle(0, 0, 3000, 2000), listOf(main), Rectangle(0, 0, 1920, 1080)),
                Triple(Rectangle(100, 50, 200, 100), listOf(main), Rectangle(100, 50, 940, 600)),
                Triple(Rectangle(100, 50, 1200, 800), emptyList(), Rectangle(100, 50, 1200, 800)),
            )

        for ((kept, screens, expected) in cases) {
            assertEquals(expected, WindowPlace(maximized = false, bounds = kept).on(screens, least).bounds, "$kept on $screens")
        }
    }
}
