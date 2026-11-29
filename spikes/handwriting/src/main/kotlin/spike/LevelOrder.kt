package spike

import com.glyphdraft.engine.ocr.OcrPage
import com.glyphdraft.engine.ocr.PageTilt
import com.glyphdraft.engine.ocr.ReadingOrder

/**
 * The rows of a page formed as they would lie on a level page. The product groups boxes into rows by their height on
 * the photo, so on a slanted page the end of a long line can come after the start of the next one.
 */
object LevelOrder {
    fun of(page: OcrPage): OcrPage {
        val tilt = PageTilt.of(page.lines.map { it.box })

        return OcrPage(
            ReadingOrder.rows(page.lines) { line ->
                val place = tilt.place(listOf(line.box), line.text)
                line.box.copy(cx = (place.start + place.end) / 2, cy = place.center)
            },
        )
    }
}
