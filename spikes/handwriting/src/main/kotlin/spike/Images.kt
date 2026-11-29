package spike

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.LineRecognizer
import com.glyphdraft.engine.ocr.LineText
import com.glyphdraft.engine.ocr.PixelImage
import com.glyphdraft.engine.ocr.TextBox
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Polygon
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Slants a page, to see how line finding copes: the picture grows so that nothing is cut off, on white. */
object Rotation {
    fun of(image: PixelImage, degrees: Double): PixelImage {
        val radians = Math.toRadians(degrees)
        val width = (image.width * abs(cos(radians)) + image.height * abs(sin(radians))).roundToInt()
        val height = (image.width * abs(sin(radians)) + image.height * abs(cos(radians))).roundToInt()
        val target = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val graphics = target.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, width, height)
        graphics.translate(width / 2.0, height / 2.0)
        graphics.rotate(radians)
        graphics.translate(-image.width / 2.0, -image.height / 2.0)
        graphics.drawImage(buffered(image), 0, 0, null)
        graphics.dispose()

        val pixels = target.getRGB(0, 0, width, height, null, 0, width)
        return PixelImage(width, height, IntArray(pixels.size) { pixels[it] and PixelImage.WHITE })
    }

    fun buffered(image: PixelImage): BufferedImage {
        val result = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
        result.setRGB(0, 0, image.width, image.height, image.pixels, 0, image.width)
        return result
    }
}

/**
 * Gives [inner] each line as dark ink on white paper: grey levels, stretched so that the paper (most of a line) becomes
 * white and the darkest ink black.
 */
class Whitening(private val inner: LineRecognizer, private val paperShare: Double) : LineRecognizer {
    override fun recognize(line: PixelImage): Outcome<LineText> = inner.recognize(whitened(line))

    override fun close() {
        inner.close()
    }

    private fun whitened(line: PixelImage): PixelImage {
        val grey = IntArray(line.pixels.size) { (line.red(it) * 299 + line.green(it) * 587 + line.blue(it) * 114) / 1000 }
        val sorted = grey.sortedArray()
        val ink = sorted[(sorted.size * INK_SHARE).toInt()]
        val paper = sorted[(sorted.size * paperShare).toInt()]
        val range = max(1, paper - ink)
        val pixels = IntArray(grey.size) { ((grey[it] - ink) * 255 / range).coerceIn(0, 255) * GREY_TO_RGB }

        return PixelImage(line.width, line.height, pixels)
    }

    private companion object {
        const val INK_SHARE = 0.01
        const val GREY_TO_RGB = 0x010101
    }
}

/** Draws the boxes of a detector on the page, numbered in reading order. */
object Overlay {
    fun save(image: PixelImage, rows: List<List<TextBox>>, target: File) {
        val picture = Rotation.buffered(image)
        val graphics = picture.createGraphics()
        graphics.stroke = BasicStroke(4f)
        graphics.font = graphics.font.deriveFont(36f)
        rows.forEachIndexed { rowNumber, row ->
            graphics.color = if (rowNumber % 2 == 0) Color.RED else Color.BLUE
            for (box in row) {
                val outline = outlineOf(box)
                graphics.drawPolygon(outline)
                graphics.drawString("${rowNumber + 1}", outline.xpoints[0], outline.ypoints[0])
            }
        }
        graphics.dispose()
        target.absoluteFile.parentFile.mkdirs()
        ImageIO.write(picture, "png", target)
    }

    private fun outlineOf(box: TextBox): Polygon {
        val cos = cos(box.angle)
        val sin = sin(box.angle)
        val outline = Polygon()
        for ((along, across) in listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1)) {
            val u = along * box.length / 2
            val v = across * box.thickness / 2
            outline.addPoint((box.cx + u * cos - v * sin).roundToInt(), (box.cy + u * sin + v * cos).roundToInt())
        }

        return outline
    }
}
