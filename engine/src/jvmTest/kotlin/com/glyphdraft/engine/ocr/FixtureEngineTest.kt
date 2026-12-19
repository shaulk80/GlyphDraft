package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.ocr.handwriting.HandwritingPages
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * The whole engine on the fixtures with the real models: no language given (the engine chooses the recognizer from the
 * image and tells the language from the text it read) and the right language given. Hebrew goes through Tesseract, the
 * rest through PP-OCR. Needs the models on disk like [FixtureOcrTest] (see [TestModels]) and does nothing without.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*FixtureEngineTest*"`
 */
class FixtureEngineTest {
    /** Fixture name, its language, largest accepted error rate. The mixed page is mostly Russian. */
    private val cases =
        listOf(
            Case("en-clean", Language.English, 0.02),
            Case("en-skew", Language.English, 0.02),
            Case("de-clean", Language.German, 0.02),
            Case("de-blur", Language.German, 0.02),
            Case("ru-clean", Language.Russian, 0.02),
            Case("ru-noise", Language.Russian, 0.02),
            Case("zh-clean", Language.Chinese, 0.02),
            Case("zh-noise", Language.Chinese, 0.02),
            Case("ja-clean", Language.Japanese, 0.02),
            Case("mixed-clean", Language.Russian, 0.05),
            Case("he-clean", Language.Hebrew, 0.02),
            Case("he-latin", Language.Hebrew, 0.02),
        )

    @Test
    fun theEngineReadsEveryFixtureWithAndWithoutALanguage() {
        val packs = setOf(ModelManifest.LATIN_CJK, ModelManifest.ESLAV, ModelManifest.HEBREW)
        val catalog = TestModels.catalogWith("FixtureEngineTest", packs)
        if (catalog == null) {
            return
        }

        val problems = ArrayList<String>()
        val paddle = PaddleReader(PaddleModels(catalog))
        OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector(), TesseractHebrewReader(catalog)).use { engine ->
            for (case in cases) {
                problems.addAll(check(engine, case, hint = null))
                problems.addAll(check(engine, case, hint = case.language))
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** A phone stores the pixels as the sensor sees them and says in the EXIF data how to turn them for viewing. */
    @Test
    fun aTurnedPhotoIsReadUpright() {
        val catalog = TestModels.catalogWith("FixtureEngineTest", setOf(ModelManifest.LATIN_CJK))
        if (catalog == null) {
            return
        }

        val page = ImageIO.read(File(TestModels.fixtures, "en-clean.png"))
        // EXIF orientation, and the clockwise quarter turns that give the stored pixels it belongs to.
        val turns = listOf(3 to 2, 6 to 3, 8 to 1)
        val problems = ArrayList<String>()
        val paddle = PaddleReader(PaddleModels(catalog))
        OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector()).use { engine ->
            for ((orientation, quarterTurns) in turns) {
                val stored = ExifJpeg.jpeg(rotated(page, quarterTurns * Math.PI / 2))
                val photo = ImageInput("orientation-$orientation.jpg", ExifJpeg.withSegment(stored, ExifJpeg.exifSegment(orientation)))
                val case = Case("en-clean", Language.English, 0.02)
                problems.addAll(check(engine, case, Language.English, photo).map { "orientation $orientation, $it" })
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** A page that was photographed or scanned on its side, which only the user can know; they turn it until it stands. */
    @Test
    fun aPageThatTheUserTurnedIsReadUpright() {
        val catalog = TestModels.catalogWith("FixtureEngineTest", setOf(ModelManifest.LATIN_CJK))
        if (catalog == null) {
            return
        }

        val page = ImageIO.read(File(TestModels.fixtures, "en-clean.png"))
        val problems = ArrayList<String>()
        val paddle = PaddleReader(PaddleModels(catalog))
        OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector()).use { engine ->
            for (turns in 1..3) {
                val lying = ImageInput("turned-$turns.png", png(rotated(page, -turns * Math.PI / 2)))
                val image = (1..turns).fold(lying) { turned, _ -> turned.turned() }
                problems.addAll(check(engine, Case("en-clean", Language.English, 0.02), Language.English, image).map { "$turns turns, $it" })
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** A photo of a page that lies at a slant: its lines have to come out in their order (#63). */
    @Test
    fun theLinesOfASlantedPageAreReadInOrder() {
        val catalog = TestModels.catalogWith("FixtureEngineTest", setOf(ModelManifest.LATIN_CJK))
        if (catalog == null) {
            return
        }

        val problems = ArrayList<String>()
        val paddle = PaddleReader(PaddleModels(catalog))
        OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector()).use { engine ->
            for (name in listOf("zh-clean", "zh-noise")) {
                val page = ImageIO.read(File(TestModels.fixtures, "$name.png"))
                for (degrees in listOf(-15, 15)) {
                    val slanted = ImageInput("$name-$degrees.png", png(rotated(page, Math.toRadians(degrees.toDouble()))))
                    val case = Case(name, Language.Chinese, 0.02)
                    // A slanted page is read in another layout, so only the text and its order are compared.
                    problems.addAll(errorRateProblems(engine, case, slanted).map { "$degrees degrees, $it" })
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    private fun errorRateProblems(engine: OnDeviceOcrEngine, case: Case, image: ImageInput): List<String> {
        val outcome = runBlocking { engine.recognize(image, case.language) }
        if (outcome is Outcome.Failure) {
            return listOf("${case.name}: ${outcome.message}")
        }

        val text = (outcome as Outcome.Success).value.text
        val rate = Cer.of(TestModels.expectedText(case.name), text)
        println("${image.name}: CER ${"%.1f".format(rate * 100)} %")
        if (rate > case.maxRate) {
            return listOf("${case.name}: CER ${rate * 100} % is above ${case.maxRate * 100} %. Read: $text")
        }

        return emptyList()
    }

    /** [page] turned clockwise by [radians] on a white ground that holds all of it. */
    private fun rotated(page: BufferedImage, radians: Double): BufferedImage {
        val width = (page.width * abs(cos(radians)) + page.height * abs(sin(radians))).roundToInt()
        val height = (page.width * abs(sin(radians)) + page.height * abs(cos(radians))).roundToInt()
        val result = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val graphics = result.createGraphics()
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, width, height)
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        graphics.translate(width / 2.0, height / 2.0)
        graphics.rotate(radians)
        graphics.drawImage(page, -page.width / 2, -page.height / 2, null)
        graphics.dispose()
        return result
    }

    private fun png(image: BufferedImage): ByteArray {
        val bytes = ByteArrayOutputStream()
        ImageIO.write(image, "png", bytes)
        return bytes.toByteArray()
    }

    /**
     * The mistakes of the M2 hand test (docs/manual/m2.md, findings 5, 6 and 8): a page whose models are missing or a
     * language that does not fit the page. Every one of them has to come back marked as low quality; right readings
     * (above) and a different but readable language (English text read with the Russian models) must not.
     */
    @Test
    fun aWrongPackOrLanguageIsMarkedLowQuality() {
        val catalog = TestModels.catalogWith("FixtureEngineTest", setOf(ModelManifest.LATIN_CJK, ModelManifest.ESLAV, ModelManifest.HEBREW))
        if (catalog == null) {
            return
        }

        // The models are all on disk, but the engine is told that the Russian and Hebrew packs are not installed.
        val withoutRussian = StubModelCatalog(installed = setOf(ModelManifest.LATIN_CJK))
        // fixture, language chosen (null: auto-detect), expected low quality, installed packs: everything or without Russian
        val cases =
            listOf(
                Wrong("ru-clean", null, expectLow = true, withoutRussian = true),
                Wrong("ru-noise", null, expectLow = true, withoutRussian = true),
                Wrong("ru-clean", Language.Hebrew, expectLow = true),
                Wrong("en-clean", Language.Hebrew, expectLow = true),
                Wrong("he-clean", Language.English, expectLow = true),
                Wrong("mixed-clean", Language.English, expectLow = true),
                Wrong("ru-clean", Language.English, expectLow = true),
                Wrong("en-clean", Language.Russian, expectLow = false),
                Wrong("de-clean", Language.English, expectLow = false),
            )

        val problems = ArrayList<String>()
        for (case in cases) {
            val installed: ModelCatalog = if (case.withoutRussian) withoutRussian else catalog
            val paddle = PaddleReader(PaddleModels(catalog))
            OnDeviceOcrEngine(AwtImageDecoder(), installed, paddle, TextLanguageDetector(), TesseractHebrewReader(catalog)).use { engine ->
                val outcome = runBlocking { engine.recognize(fixtureImage(case.name), case.language) }
                val label = "${case.name} (${case.language?.code ?: "auto"}${if (case.withoutRussian) ", without Russian" else ""})"
                println("$label: $outcome")
                if (outcome is Outcome.Success && outcome.value.lowQuality != case.expectLow) {
                    problems.add("$label: lowQuality is ${outcome.value.lowQuality}, expected ${case.expectLow}")
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    private class Wrong(val name: String, val language: Language?, val expectLow: Boolean, val withoutRussian: Boolean = false)

    /**
     * Auto-detect on the handwriting fixtures (#64). A page of a language the device reads has to come back as that
     * language, without a warning. Handwritten Hebrew cannot be told from the page yet; it must at least come back
     * marked as low quality.
     */
    @Test
    fun autoDetectOnHandwritingFindsTheLanguageOrDoubtsTheReading() {
        val packs = setOf(ModelManifest.LATIN_CJK, ModelManifest.ESLAV, ModelManifest.HEBREW)
        val catalog = TestModels.catalogWith("FixtureEngineTest", packs)
        if (catalog == null) {
            return
        }

        val problems = ArrayList<String>()
        val paddle = PaddleReader(PaddleModels(catalog))
        OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector(), TesseractHebrewReader(catalog)).use { engine ->
            for (page in HandwritingPages.load()) {
                val outcome = runBlocking { engine.recognize(ImageInput(page.image.name, page.image.readBytes()), null) }
                if (outcome is Outcome.Failure) {
                    problems.add("${page.name}: ${outcome.message}")
                    continue
                }

                val result = (outcome as Outcome.Success).value
                println("${page.name}: ${result.language.code}${if (result.lowQuality) ", marked low quality" else ""}")
                val found = result.language == page.language && !result.lowQuality
                val doubted = page.language == Language.Hebrew && result.lowQuality
                if (!found && !doubted) {
                    problems.add("${page.name}: read as ${result.language.code}, low quality ${result.lowQuality}")
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    private fun fixtureImage(name: String): ImageInput = ImageInput("$name.png", File(TestModels.fixtures, "$name.png").readBytes())

    private fun check(
        engine: OnDeviceOcrEngine,
        case: Case,
        hint: Language?,
        image: ImageInput = fixtureImage(case.name),
    ): List<String> {
        val label = "${case.name} (${hint?.code ?: "no language"})"

        val started = System.nanoTime()
        val outcome = runBlocking { engine.recognize(image, hint) }
        val millis = (System.nanoTime() - started) / NANOS_PER_MILLI

        if (outcome is Outcome.Failure) {
            return listOf("$label: ${outcome.message}")
        }

        val result = (outcome as Outcome.Success).value
        val rate = Cer.of(TestModels.expectedText(case.name), result.text)
        println("$label: ${result.language.code}, detected=${result.detected}, CER ${"%.1f".format(rate * 100)} %, $millis ms")

        val problems = ArrayList<String>()
        if (result.language != case.language) {
            problems.add("$label: language ${result.language.code}, expected ${case.language.code}")
        }

        if (result.lowQuality) {
            problems.add("$label: marked as low quality")
        }

        // The error rate ignores whitespace, so the line breaks are compared on their own: one text line per line, no empty ones.
        if (result.text.lines().any { it.isBlank() }) {
            problems.add("$label: the text has an empty line: ${result.text.replace("\n", "<LF>")}")
        }

        // No fixture has a wrapped line: each is meant to end where it does.
        if (result.runningText != result.text) {
            problems.add("$label: lines were joined: ${result.runningText.replace("\n", "<LF>")}")
        }

        if (result.detected != (hint == null)) {
            problems.add("$label: detected flag is ${result.detected}")
        }

        if (rate > case.maxRate) {
            problems.add("$label: CER ${rate * 100} % is above ${case.maxRate * 100} %. Read: ${result.text}")
        }

        return problems
    }

    private class Case(val name: String, val language: Language, val maxRate: Double)

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
