package com.glyphdraft.ui.state

import com.glyphdraft.core.Settings

/**
 * The kinds of data that can leave the device, each in a [step]. The user agrees to each of them apart, once for every
 * service (decisions 0051 and 0054), and can withdraw each.
 */
enum class SentKind(val step: OnlineStep) {
    Images(OnlineStep.Reading),
    Audio(OnlineStep.Speech),
    ImageText(OnlineStep.Translation),
    AudioText(OnlineStep.Translation),
    TypedText(OnlineStep.Translation),
}

/** An online service, whatever its steps; its API key serves them all. */
data class OnlineService(val id: String, val name: String)

/** The user's agreement that data of this [kind] is sent to the [service]. */
data class Consent(val kind: SentKind, val service: OnlineService)

/** The ids of the services that the user agreed to send data of this [kind] to. */
fun Settings.agreedTo(kind: SentKind): Set<String> =
    when (kind) {
        SentKind.Images -> onlineConsents
        SentKind.Audio -> recognitionConsents
        SentKind.ImageText -> translationConsents
        SentKind.AudioText -> audioTranslationConsents
        SentKind.TypedText -> typedTranslationConsents
    }

internal fun Settings.agreeing(kind: SentKind, serviceId: String): Settings = withAgreed(kind, agreedTo(kind) + serviceId)

internal fun Settings.withdrawing(kind: SentKind, serviceId: String): Settings = withAgreed(kind, agreedTo(kind) - serviceId)

private fun Settings.withAgreed(kind: SentKind, serviceIds: Set<String>): Settings =
    when (kind) {
        SentKind.Images -> copy(onlineConsents = serviceIds)
        SentKind.Audio -> copy(recognitionConsents = serviceIds)
        SentKind.ImageText -> copy(translationConsents = serviceIds)
        SentKind.AudioText -> copy(audioTranslationConsents = serviceIds)
        SentKind.TypedText -> copy(typedTranslationConsents = serviceIds)
    }

/** What the user agreed to send in [step], also to services that are not chosen now. */
fun AppState.consentsOf(step: OnlineStep): List<Consent> =
    SentKind.entries.filter { it.step == step }.flatMap { kind ->
        onlineServices.filter { it.id in settings.agreedTo(kind) }.map { Consent(kind, it) }
    }
