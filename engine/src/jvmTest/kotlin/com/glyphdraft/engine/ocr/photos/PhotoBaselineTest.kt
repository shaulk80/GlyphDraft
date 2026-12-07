package com.glyphdraft.engine.ocr.photos

import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.PaddleModels
import com.glyphdraft.engine.ocr.PaddleReader
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.TesseractHebrewReader
import com.glyphdraft.engine.ocr.handwriting.readAndScore
import java.io.File
import kotlin.test.Test

/**
 * Reads the photo fixtures and the scans of the same texts with the shipped models, each in its own language, and writes
 * the error rates to `build/reports/photos/baseline.md` (scripts/build.ps1 prints it). Accuracy never fails this test
 * (docs/plan.md, M6 task 4); a photo or a model that cannot be used does. Needs the models (see [TestModels]); without
 * them it does nothing and removes an older report.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*PhotoBaselineTest*"`
 */
class PhotoBaselineTest {
    private val report = File("build/reports/photos/baseline.md")

    @Test
    fun theErrorRatesOfPhotosAreReportedBesideThoseOfTheScans() {
        val catalog = TestModels.catalogWith("PhotoBaselineTest", ModelManifest.packs.map { it.pack.id }.toSet())
        if (catalog == null) {
            report.delete()
            return
        }

        val paddle = PaddleReader(PaddleModels(catalog))
        val engine = OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector(), TesseractHebrewReader(catalog))
        val scores = engine.use { open -> PhotoPages.load().map { score(open, it) } }

        val markdown = PhotoReport.markdown(scores)
        report.parentFile.mkdirs()
        report.writeText(markdown, Charsets.UTF_8)
        println(markdown)
    }

    private fun score(engine: OnDeviceOcrEngine, case: PhotoCase): PhotoScore {
        val expected = case.expected.readText(Charsets.UTF_8)
        val photo = engine.readAndScore(case.name, case.photo.readBytes(), expected, case.language, case.letterCase)
        val scan = engine.readAndScore(case.scan.name, case.scan.readBytes(), expected, case.language, case.letterCase)

        return PhotoScore(case, photo.errorRate, scan.errorRate, photo.note)
    }
}
