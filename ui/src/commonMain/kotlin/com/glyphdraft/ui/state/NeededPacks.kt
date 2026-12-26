package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.isInstalled
import com.glyphdraft.core.outdatedPacks
import com.glyphdraft.core.packFor
import com.glyphdraft.core.packsForRoute
import com.glyphdraft.core.reading
import com.glyphdraft.core.speechPack
import com.glyphdraft.core.usableLanguages

/** The packs that have to be installed before [language] can be read (null: auto-detect); empty when none has to. */
internal fun ModelCatalog.packsNeededFor(language: Language?): List<ModelPack> {
    if (language != null) {
        val pack = packFor(language)
        return listOfNotNull(pack?.takeUnless { isInstalled(it) })
    }

    // After an update that replaced models, auto-detect would choose among what is left and read the page wrongly.
    val outdated = outdatedPacks()
    if (outdated.isNotEmpty()) {
        return outdated
    }

    // Translation and speech models do not count: a device with only those still has no way to read.
    if (usableLanguages().isEmpty()) {
        return listOfNotNull(packs.reading().firstOrNull())
    }

    return emptyList()
}

/**
 * The speech pack that has to be installed before audio in [language] can be heard (null: auto-detect); empty when
 * one that hears it is installed, or when the app has none for it (the recognizer then says what is wrong).
 */
internal fun ModelCatalog.speechPacksNeededFor(language: Language?): List<ModelPack> {
    val pack = packs.speechPack(installedPackIds.value, language)
    return listOfNotNull(pack?.takeUnless { isInstalled(it) })
}

/**
 * The translation packs of the route from [from] to [to] that are not installed yet, in order of use (empty when
 * the translation can run now); null when the pair has no route.
 */
internal fun ModelCatalog.packsNeededForTranslation(from: Language, to: Language): List<ModelPack>? =
    packsForRoute(from, to)?.filterNot { isInstalled(it) }
