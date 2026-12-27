package com.glyphdraft.desktop

import com.glyphdraft.engine.log.FileLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class AppExitTest {
    private val events = ArrayList<String>()
    private val engineStops = CompletableDeferred<Unit>()
    private val log = FileLog(Files.createTempDirectory("glyphdraft-exit").resolve("glyphdraft.log"))

    private fun CoroutineScope.exit(patience: Duration) =
        AppExit(this, { events += "models released" }, log, patience).apply {
            stopWork = {
                events += "stopping"
                engineStops.await()
            }
        }

    @Test
    fun theModelsAreReleasedWhenTheEngineHasStoppedAndNotBefore() {
        runBlocking {
            val exit = exit(patience = 1.minutes)

            exit.leave { events += "end" }
            exit.leave { events += "a second end" }
            yield()
            assertTrue(exit.isLeaving)
            assertEquals(listOf("stopping"), events)

            engineStops.complete(Unit)
        }
        assertEquals(listOf("stopping", "models released", "end"), events)
    }

    @Test
    fun anEngineThatDoesNotStopKeepsItsModelsAndTheAppEnds() {
        runBlocking { exit(patience = 50.milliseconds).leave { events += "end" } }

        assertEquals(listOf("stopping", "end"), events)
    }
}
