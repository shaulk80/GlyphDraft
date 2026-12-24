package spike

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackName
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.ocr.BoxDetector
import com.glyphdraft.engine.ocr.LineRecognizer
import com.glyphdraft.engine.ocr.PaddleModelSource
import com.glyphdraft.engine.ocr.PaddleReader
import kotlinx.coroutines.runBlocking

/**
 * Which recognizer the product's auto-detect ([PaddleReader.chooseBest]) picks for each page, when it may choose among
 * [candidates]: the choice compares confidences, which need not be comparable between model families.
 */
class Choice(private val detector: Config, private val candidates: List<String>) {
    private val source =
        object : PaddleModelSource {
            override fun openDetector(): Outcome<BoxDetector> = Models.openDetector(detector.detector, detector.longSide)

            override fun openRecognizer(packId: String): Outcome<LineRecognizer> {
                val spec = Models.recognizers[packId] ?: return Outcome.Failure("Unknown recognizer '$packId'.")

                return spec.open(spec.folder(spec.languages.first()))
            }
        }

    /** One line per page: its name, its language and the recognizer that was chosen. */
    fun of(pages: List<Page>): Outcome<List<String>> {
        val bench = Bench(pages, 0.0)
        val packs = candidates.map { ModelPack(it, PackName.LatinChineseJapanese, Models.recognizers[it]?.languages.orEmpty(), 0) }

        return PaddleReader(source).use { reader ->
            val lines = ArrayList<String>()
            for (page in pages) {
                val chosen =
                    bench.image(page).flatMap { image ->
                        runBlocking { reader.detectRows(image).flatMap { rows -> runBlocking { reader.chooseBest(image, rows, packs) } } }
                    }
                when (chosen) {
                    is Outcome.Failure -> return@use chosen
                    is Outcome.Success -> lines.add("${page.name}\t${page.language.code}\t${chosen.value.id}")
                }
            }

            Outcome.Success(lines)
        }
    }
}
