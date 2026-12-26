package com.glyphdraft.engine.models

import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.Outcome
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * For tests that ask the real model servers. A server now and then refuses a CI runner for a moment (issue 171), so what
 * was refused or not answered is asked for once more. A wrong size, a wrong checksum or a missing file is final at once:
 * finding these is what the tests are for.
 */
internal object NetworkRetry {
    /** The build prints the lines of a test that begin with this (`engine/build.gradle.kts`). */
    private const val LOG_MARK = "RETRY:"
    private const val TOO_MANY_REQUESTS = 429
    private val SERVER_ERRORS = 500..599

    /** As long as `Invoke-Gradle` waits (`scripts/Common.ps1`). */
    private val PAUSE = 30.seconds

    /** What [ask] gives for each of [items]. There is one [pause] for all that are asked again, not one for each. */
    fun <K, T> outcomesOf(
        items: List<K>,
        pause: Duration = PAUSE,
        log: (String) -> Unit = ::println,
        ask: (K) -> Outcome<T>,
    ): Map<K, Outcome<T>> {
        val first = items.associateWith(ask)
        val refused = first.filterValues(::isTransient)
        if (refused.isEmpty()) {
            return first
        }

        val example = refused.values.first()
        log("$LOG_MARK ${refused.size} of ${items.size} requests to a model server failed; waiting $pause and trying once more: $example")
        Thread.sleep(pause.inWholeMilliseconds)

        return first + refused.keys.associateWith(ask)
    }

    private fun isTransient(outcome: Outcome<*>): Boolean =
        when (val problem = (outcome as? Outcome.Failure)?.problem) {
            is DownloadProblem.Unreachable, is DownloadProblem.Failed -> true
            is DownloadProblem.Refused -> problem.status == TOO_MANY_REQUESTS || problem.status in SERVER_ERRORS
            else -> false
        }
}
