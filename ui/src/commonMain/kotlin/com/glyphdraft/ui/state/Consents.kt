package com.glyphdraft.ui.state

import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Settings

/** An online service, whatever its steps; its API key and the user's consent serve them all. */
data class OnlineService(val id: String, val name: String)

/** The question whether data may be sent to the [service]; the [step] waits for the answer, which counts for every step. */
data class ConsentRequest(val service: OnlineService, val step: OnlineStep)

internal fun Settings.agreeing(serviceId: String): Settings = copy(serviceConsents = serviceConsents + serviceId)

internal fun Settings.withdrawing(serviceId: String): Settings = copy(serviceConsents = serviceConsents - serviceId)

/** What to ask before the next run of [step]; null when nothing leaves the device in it, or when the user agreed already. */
internal fun AppState.consentMissingFor(step: OnlineStep): ConsentRequest? =
    nextService(step)?.takeIf { it.id !in settings.serviceConsents }?.let { ConsentRequest(it, step) }

/** The service that the next run of [step] sends to; null when the step is done on the device. */
private fun AppState.nextService(step: OnlineStep): OnlineService? =
    when (step) {
        OnlineStep.Reading -> nextReader?.let { OnlineService(it.id, it.name) }
        OnlineStep.Speech -> chosenRecognizer?.let { OnlineService(it.id, it.name) }
        OnlineStep.Translation -> chosenTranslator?.let { OnlineService(it.id, it.name) }
    }
