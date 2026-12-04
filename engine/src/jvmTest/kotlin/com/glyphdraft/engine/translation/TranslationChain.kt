package com.glyphdraft.engine.translation

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import com.glyphdraft.core.map
import com.glyphdraft.core.packsForRoute
import com.glyphdraft.core.translationRoutes
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.models.ModelManifest

/** An input that went the whole way: what was recognized, and the translation of its running text, as the apps make it. */
internal data class TranslatedInput(val recognition: RecognitionResult, val translation: Translation)

/**
 * The way from an input to its translation through the engine the apps use ([OnDeviceEngine]): recognize, then translate
 * what was recognized. A step that breaks (no reading, another language than the expected one, no translation, another
 * route than planned) is an [Outcome.Failure]. How close a translation is to that of the exact text ([chrfAgainst]) is
 * a figure, not a step.
 */
internal class TranslationChain(private val engine: OnDeviceEngine) {
    /** [hint] is the language the user chose, null for auto-detect; [from] is the language the image is in. */
    suspend fun run(image: ImageInput, hint: Language?, from: Language, to: Language): Outcome<TranslatedInput> =
        when (val read = engine.engine.recognize(image, hint)) {
            is Outcome.Failure -> Outcome.Failure("reading failed: ${read.message}", read.cause)
            is Outcome.Success -> translate(read.value, from, to)
        }

    /** The translation of [recognition], which has to be in the language [from]. */
    suspend fun translate(recognition: RecognitionResult, from: Language, to: Language): Outcome<TranslatedInput> {
        if (recognition.language != from) {
            return Outcome.Failure("the engine found ${recognition.language.code}, not ${from.code}")
        }

        return translated(recognition.runningText, from, to).map { TranslatedInput(recognition, it) }
    }

    /** The translation of [text]; one that is empty or took another route than planned is a failure. */
    suspend fun translated(text: String, from: Language, to: Language): Outcome<Translation> {
        val translation =
            when (val outcome = engine.translator.translate(text, from, to)) {
                is Outcome.Failure -> return Outcome.Failure("translation failed: ${outcome.message}", outcome.cause)
                is Outcome.Success -> outcome.value
            }
        val planned = engine.catalog.translationRoutes().route(from, to)
        if (translation.route != planned) {
            return Outcome.Failure("route ${routeOf(translation.route)}, expected ${planned?.let(::routeOf)}")
        }

        if (translation.text.isBlank()) {
            return Outcome.Failure("the translation is empty")
        }

        return Outcome.Success(translation)
    }

    /** chrF of [translation] against the translation of [exactText] by the same models. */
    suspend fun chrfAgainst(translation: Translation, exactText: String): Outcome<Double> =
        translated(exactText, translation.from, translation.to).map { expected ->
            Chrf.score(listOf(translation.text), listOf(expected.text))
        }

    companion object {
        val READING_PACKS = setOf(ModelManifest.LATIN_CJK, ModelManifest.ESLAV, ModelManifest.HEBREW)

        /** What CI downloads for the translation tests; the other directions are measured when they are in the models folder. */
        val CI_DIRECTIONS = setOf("mt-en-de", "mt-de-en", "mt-en-fr")

        /** The target of the fixture sets that have one per language: English into German, every other one into English. */
        fun targetOf(language: Language): Language = if (language == Language.English) Language.German else Language.English

        /** The translation packs of the route that are not installed. The reading packs are not asked for here. */
        fun missingModels(catalog: ModelCatalog, from: Language, to: Language): List<String> {
            val packs = catalog.packsForRoute(from, to) ?: return listOf("a route")
            return packs.map { it.id }.filter { it !in catalog.installedPackIds.value }
        }

        fun routeOf(route: List<Language>): String = route.joinToString(">") { it.code }
    }
}
