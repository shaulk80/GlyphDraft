package com.glyphdraft.ui.state

import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Settings

/** An online service, whatever its steps; its API key and the user's consent serve them all. */
data class OnlineService(val id: String, val name: String)

/** The question whether data may be sent to the [service]; the [step] waits for the answer, which counts for every step. */
data class ConsentRequest(val service: OnlineService, val step: OnlineStep)

internal fun Settings.agreeing(serviceId: String): Settings = copy(serviceConsents = serviceConsents + serviceId)

internal fun Settings.withdrawing(serviceId: String): Settings = copy(serviceConsents = serviceConsents - serviceId)
