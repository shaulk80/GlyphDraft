package com.glyphdraft.engine.translation

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.JvmAudioDecoder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * An image to a translation with the real models ([ImageTranslationChain]): the engine reads the fixture without being
 * told the language, and the language it found goes to the translator with the target. Latin and non-Latin sources,
 * routes of one, two and three models, Hebrew in and out. Handwritten pages: [HandwritingTranslationTest].
 *
 * There is no hand translation of the fixture texts, so the figure is a consistency one: chrF of the translation of what was
 * read against the translation of the exact text of the fixture (`.txt`) by the same models. It measures what a reading
 * mistake costs the translation, not the quality of the translation (that is [FixtureTranslationTest]). A case needs the
 * reading pack and every model of its route; one that is not installed is left out and says so.
 *
 * On CI the cases of [ImageTranslationChain.CI_DIRECTIONS] run (English, German and French, the directions
 * [FixtureTranslationTest] downloads); with more models in the models folder (see [TestModels]) the others run as well.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*FixtureImageTranslationTest*"`
 */
class FixtureImageTranslationTest {
    /** Fixture, the language it is in, the target. */
    private val cases =
        listOf(
            Case("en-clean", Language.English, Language.German),
            Case("en-skew", Language.English, Language.German),
            Case("de-clean", Language.German, Language.English),
            Case("de-blur", Language.German, Language.English),
            Case("de-clean", Language.German, Language.French),
            Case("ru-clean", Language.Russian, Language.English),
            Case("ru-noise", Language.Russian, Language.German),
            Case("zh-clean", Language.Chinese, Language.English),
            Case("zh-noise", Language.Chinese, Language.English),
            Case("ja-clean", Language.Japanese, Language.English),
            Case("ja-clean", Language.Japanese, Language.German),
            Case("he-clean", Language.Hebrew, Language.English),
            Case("he-clean", Language.Hebrew, Language.German),
            Case("ru-clean", Language.Russian, Language.Hebrew),
            Case("en-clean", Language.English, Language.Hebrew),
            Case("de-clean", Language.German, Language.Hebrew),
        )

    @Test
    fun anImageIsReadAndTranslatedAsTheExactTextWouldBe() {
        val packs = ImageTranslationChain.READING_PACKS + ImageTranslationChain.CI_DIRECTIONS
        val catalog = TestModels.catalogWith("FixtureImageTranslationTest", packs) ?: return

        val failures = ArrayList<String>()
        var run = 0
        OnDeviceEngine(TestModels.modelsFolder(), AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            val chain = ImageTranslationChain(engine)
            for (case in cases) {
                val missing = ImageTranslationChain.missingModels(catalog, case.from, case.to)
                if (missing.isNotEmpty()) {
                    println("${case.label} not run: $missing not installed.")
                    continue
                }

                run++
                check(chain, case)?.let(failures::add)
            }
        }

        println("$run of ${cases.size} cases run.")
        assertTrue(run > 0, "No case could run.")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /** What is wrong with [case], or null. */
    private fun check(chain: ImageTranslationChain, case: Case): String? {
        val image = ImageInput("${case.fixture}.png", File(TestModels.fixtures, "${case.fixture}.png").readBytes())
        val exactText = TestModels.expectedText(case.fixture).trim()
        val started = System.nanoTime()
        val translated =
            when (val outcome = runBlocking { chain.run(image, null, case.from, case.to) }) {
                is Outcome.Failure -> return "${case.label}: ${outcome.message}"
                is Outcome.Success -> outcome.value
            }
        val chrf =
            when (val outcome = runBlocking { chain.chrfAgainst(translated.translation, exactText) }) {
                is Outcome.Failure -> return "${case.label}: ${outcome.message}"
                is Outcome.Success -> outcome.value
            }

        val seconds = (System.nanoTime() - started) / NANOS_PER_SECOND
        val route = ImageTranslationChain.routeOf(translated.translation.route)
        println("${case.label} chrF %.1f against the exact text (route %s, %.1f s)".format(chrf, route, seconds))
        println("  read:       ${translated.recognition.text.replace("\n", " / ")}")
        println("  translated: ${translated.translation.text.replace("\n", " / ")}")

        if (chrf < MINIMUM_CHRF) {
            return "${case.label}: chrF %.1f is under %.1f. Translated: ${translated.translation.text}".format(chrf, MINIMUM_CHRF)
        }

        return null
    }

    private class Case(val fixture: String, val from: Language, val to: Language) {
        val label: String get() = "$fixture ${from.code} to ${to.code}"
    }

    private companion object {
        const val MINIMUM_CHRF = 85.0
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
