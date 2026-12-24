package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack

/**
 * What the user should know about translating one pair: the languages the text passes through between source and
 * target ([via], empty for a direct pair), the models still to download ([missing]) and whether any model of the route
 * is experimental (weak quality or unchecked, decision 0012).
 */
data class RouteInfo(
    val via: List<Language>,
    val missing: List<ModelPack>,
    val experimental: Boolean,
)

/** The route from [from] to [to] over the models the app knows, installed or not (or the direct one of an online translator); null when the pair has none. */
fun AppState.routeInfo(from: Language, to: Language): RouteInfo? {
    // An online translator takes every pair directly: no models, no pivot language.
    if (translatesOnline) {
        return RouteInfo(via = emptyList(), missing = emptyList(), experimental = false)
    }

    val steps = translationRoutes.steps(from, to)
    if (steps == null) {
        return null
    }

    val routePacks = steps.mapNotNull { step -> packs.firstOrNull { it.direction == step } }
    return RouteInfo(
        via = steps.dropLast(1).map { it.to },
        missing = routePacks.filterNot { isInstalled(it) },
        experimental = routePacks.any { it.experimental },
    )
}
