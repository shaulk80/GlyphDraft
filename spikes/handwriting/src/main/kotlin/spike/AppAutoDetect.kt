package spike

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.JavaCppNativeLibraries
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.PaddleModels
import com.glyphdraft.engine.ocr.PaddleReader
import com.glyphdraft.engine.ocr.TesseractHebrewReader
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking

/**
 * What the shipped app makes of a page when no language is given: its own engine, with every reading pack of the
 * engine's test models installed.
 */
object AppAutoDetect {
    private val models = File("engine/build/test-models").toPath()
    private val natives = File("data/spike-models/m4/javacpp").toPath()

    /** One line per page: name, true language, detected language, CER and whether the app doubts the reading. */
    fun of(pages: List<Page>): Outcome<List<String>> =
        JavaCppNativeLibraries.prepare(natives).flatMap {
            val catalog = FileModelCatalog(ModelManifest.packs, models)
            val paddle = PaddleReader(PaddleModels(catalog))
            OnDeviceOcrEngine(AwtImageDecoder(), catalog, paddle, TextLanguageDetector(), TesseractHebrewReader(catalog))
                .use { engine -> Outcome.Success(pages.map { line(engine, it) }) }
        }

    private fun line(engine: OnDeviceOcrEngine, page: Page): String {
        val found =
            try {
                when (val read = runBlocking { engine.recognize(ImageInput(page.image.name, page.image.readBytes()), null) }) {
                    is Outcome.Failure -> read.message
                    is Outcome.Success -> {
                        val doubt = if (read.value.lowQuality) ", marked low quality" else ""
                        "${read.value.language.code}\t${"%.1f".format(page.errorRate(read.value.text) * 100)}$doubt"
                    }
                }
            } catch (e: IOException) {
                "${page.image.path} could not be read: ${e.message}"
            }

        return "${page.name}\t${page.language.code}\t$found"
    }
}
