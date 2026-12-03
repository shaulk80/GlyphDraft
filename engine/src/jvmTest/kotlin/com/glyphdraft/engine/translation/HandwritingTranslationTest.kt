package com.glyphdraft.engine.translation

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.ocr.handwriting.HandwritingPage
import com.glyphdraft.engine.ocr.handwriting.HandwritingPages
import com.glyphdraft.engine.ocr.handwriting.HandwritingScore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * A handwritten page to a translation with the real models ([ImageTranslationChain]), as a user would do it: auto-detect,
 * except for Hebrew, which has to be chosen because handwritten Hebrew is not detected (decision 0023). English goes
 * into German, every other language into English. A page needs the model of its direction; one without is left out.
 *
 * The figure is a chrF: what the reading mistakes cost the translation, not how good the translation is. Both sides are
 * translated line by line (the lines that were read against the lines of the page's exact text), because the exact text
 * has no line places from which the app would judge which lines to join; joining them differently would lower the figure
 * without a reading mistake. It is written to `build/reports/handwriting/translation.md` (scripts/build.ps1 prints it)
 * and never fails the test; a step that breaks does. Without the models the test does nothing and removes an older report.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*HandwritingTranslationTest*"`
 */
class HandwritingTranslationTest {
    private val report = File("build/reports/handwriting/translation.md")

    @Test
    fun aHandwrittenPageIsReadAndTranslated() {
        val packs = ImageTranslationChain.READING_PACKS + ImageTranslationChain.CI_DIRECTIONS
        val catalog = TestModels.catalogWith("HandwritingTranslationTest", packs)
        if (catalog == null) {
            report.delete()
            return
        }

        val (runnable, notRun) =
            HandwritingPages.load().partition {
                ImageTranslationChain.missingModels(catalog, it.language, targetOf(it.language)).isEmpty()
            }
        val failures = ArrayList<String>()
        val translations = ArrayList<PageTranslation>()
        OnDeviceEngine(TestModels.modelsFolder(), AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            val chain = ImageTranslationChain(engine)
            for (page in runnable) {
                when (val outcome = runBlocking { translate(chain, page) }) {
                    is Outcome.Failure -> failures.add("${page.name}: ${outcome.message}")
                    is Outcome.Success -> translations.add(outcome.value)
                }
            }
        }

        val markdown = TranslationReport.markdown(translations, notRun.map { it.name })
        report.parentFile.mkdirs()
        report.writeText(markdown, Charsets.UTF_8)
        println(markdown)

        assertTrue(runnable.isNotEmpty(), "No page could run.")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    private fun targetOf(language: Language): Language = if (language == Language.English) Language.German else Language.English

    private suspend fun translate(chain: ImageTranslationChain, page: HandwritingPage): Outcome<PageTranslation> {
        val image = ImageInput(page.image.name, page.image.readBytes())
        val expected = page.expected.readText(Charsets.UTF_8).trim()
        val hint = page.language.takeIf { it == Language.Hebrew }
        val to = targetOf(page.language)
        val started = System.nanoTime()
        val outcome = chain.run(image, hint, page.language, to)
        val seconds = (System.nanoTime() - started) / NANOS_PER_SECOND
        val translated =
            when (outcome) {
                is Outcome.Failure -> {
                    // Finding no text is a reading result (everything is missed), as in the baseline.
                    if (outcome.message != NOTHING_READ) {
                        return outcome
                    }

                    val note = OnDeviceOcrEngine.NO_TEXT
                    return Outcome.Success(PageTranslation(page, to, errorRate = 1.0, chrf = 0.0, seconds, note))
                }
                is Outcome.Success -> outcome.value
            }

        val read = translated.recognition
        println("${page.name} read:       ${read.runningText.replace("\n", " / ")}")
        println("${page.name} translated: ${translated.translation.text.replace("\n", " / ")}")
        val errorRate = HandwritingScore.errorRate(expected, read.text, page.letterCase)
        val note = if (read.lowQuality) "marked low quality" else ""

        val lines =
            when (val byLine = chain.translated(read.text, page.language, to)) {
                is Outcome.Failure -> return byLine
                is Outcome.Success -> byLine.value
            }

        return chain.chrfAgainst(lines, expected).map { chrf -> PageTranslation(page, to, errorRate, chrf, seconds, note) }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val NOTHING_READ = "reading failed: ${OnDeviceOcrEngine.NO_TEXT}"
    }
}
