package com.glyphdraft.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.glyphdraft.engine.log.FileLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The way out of the app. What runs is stopped before the [models] are released: a model that is released while an engine
 * works with it crashes the process. The window is gone meanwhile ([isLeaving]), because an engine can need seconds to
 * leave its native step.
 */
internal class AppExit(
    private val scope: CoroutineScope,
    private val models: AutoCloseable,
    private val log: FileLog,
    private val patience: Duration = 15.seconds,
) {
    /** Returns when no engine works any more. Until the app has its controller there is nothing to stop. */
    var stopWork: suspend () -> Unit = {}

    var isLeaving by mutableStateOf(false)
        private set

    /** Calls [end] when the app may end. When an engine does not stop, the models are left to the end of the process. */
    fun leave(end: () -> Unit) {
        if (isLeaving) {
            return
        }

        isLeaving = true
        scope.launch {
            val stopped = withTimeoutOrNull(patience) { stopWork() } != null
            if (stopped) {
                models.close()
            } else {
                log.info("An engine is still at work after $patience; the app ends without it")
            }
            end()
        }
    }
}
