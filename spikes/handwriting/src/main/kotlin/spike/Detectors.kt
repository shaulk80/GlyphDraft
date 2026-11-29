package spike

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.BoxDetector
import com.glyphdraft.engine.ocr.DetectionPostProcessor
import com.glyphdraft.engine.ocr.ImageOps
import com.glyphdraft.engine.ocr.PixelImage
import com.glyphdraft.engine.ocr.ReadingOrder
import com.glyphdraft.engine.ocr.TextBox
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The product's `TextDetector` with the input size and the post-processing as parameters, so that another detector or
 * another size can be tried. Input and output are the same for the v5 and v6 detectors (their `inference.yml`).
 */
class SizedDetector(
    private val session: OrtSession,
    private val longSide: Int,
    private val postProcessor: DetectionPostProcessor,
) : BoxDetector {
    private val inputName = session.inputNames.first()

    override fun detect(image: PixelImage): Outcome<List<TextBox>> {
        val width = fitToModel(image.width, image)
        val height = fitToModel(image.height, image)
        val input = normalise(ImageOps.resize(image, width, height))
        val shape = longArrayOf(1, 3, height.toLong(), width.toLong())

        return try {
            OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input), shape).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { result ->
                    val buffer = (result[0] as OnnxTensor).floatBuffer
                    val probabilities = FloatArray(buffer.remaining()).also { buffer.get(it) }
                    val scaleX = image.width.toDouble() / width
                    val scaleY = image.height.toDouble() / height
                    Outcome.Success(postProcessor.boxes(probabilities, width, height, scaleX, scaleY))
                }
            }
        } catch (e: OrtException) {
            Outcome.Failure("Text detection failed: ${e.message}", e)
        }
    }

    override fun close() {
        session.close()
    }

    private fun fitToModel(side: Int, image: PixelImage): Int {
        val scale = min(1.0, longSide.toDouble() / max(image.width, image.height))
        return max(STRIDE, ((side * scale) / STRIDE).roundToInt() * STRIDE)
    }

    private fun normalise(image: PixelImage): FloatArray {
        val plane = image.width * image.height
        val input = FloatArray(3 * plane)
        for (i in 0 until plane) {
            input[i] = (image.blue(i) / 255f - MEAN[0]) / STD[0]
            input[plane + i] = (image.green(i) / 255f - MEAN[1]) / STD[1]
            input[2 * plane + i] = (image.red(i) / 255f - MEAN[2]) / STD[2]
        }

        return input
    }

    private companion object {
        const val STRIDE = 32
        val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }
}

/** Gives one box for every row of [inner]: a recognizer of whole lines wants the line, not its pieces. */
class RowMergingDetector(private val inner: BoxDetector) : BoxDetector {
    override fun detect(image: PixelImage): Outcome<List<TextBox>> =
        when (val detected = inner.detect(image)) {
            is Outcome.Failure -> detected
            is Outcome.Success -> Outcome.Success(ReadingOrder.rows(detected.value).mapNotNull(::merged))
        }

    override fun close() {
        inner.close()
    }

    private fun merged(row: List<TextBox>): TextBox? {
        if (row.size == 1) {
            return row.first()
        }

        val corners = row.flatMap(::cornersOf)
        val xs = DoubleArray(corners.size) { corners[it].first }
        val ys = DoubleArray(corners.size) { corners[it].second }

        return TextBox.around(xs, ys, corners.size)
    }

    private fun cornersOf(box: TextBox): List<Pair<Double, Double>> {
        val cos = cos(box.angle)
        val sin = sin(box.angle)

        return listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).map { (along, across) ->
            val u = along * box.length / 2
            val v = across * box.thickness / 2
            (box.cx + u * cos - v * sin) to (box.cy + u * sin + v * cos)
        }
    }
}
