package spike

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.LineRecognizer
import com.glyphdraft.engine.ocr.LineText
import com.glyphdraft.engine.ocr.PixelImage
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * TrOCR on ONNX Runtime: the image encoder reads the line, the text decoder writes it one token at a time, always the
 * most likely one (the models' own settings may ask for beam search; not done here). A decoder with a
 * `use_cache_branch` input (Optimum's merged export) keeps a key and value cache; one without reads every token again.
 */
class TrOcrRecognizer(
    private val encoder: OrtSession,
    private val decoder: OrtSession,
    private val tokens: TrOcrTokens,
    private val kernel: Kernel,
    private val startId: Long,
) : LineRecognizer {
    private val env = OrtEnvironment.getEnvironment()
    private val cached = USE_CACHE in decoder.inputNames

    override fun recognize(line: PixelImage): Outcome<LineText> =
        try {
            pixels(line).use { input ->
                encoder.run(mapOf("pixel_values" to input)).use { encoded ->
                    val hidden = encoded.get("last_hidden_state").get() as OnnxTensor
                    val ids = if (cached) writeWithCache(hidden) else writeWithoutCache(hidden)
                    Outcome.Success(LineText(tokens.text(ids), 1f))
                }
            }
        } catch (e: OrtException) {
            Outcome.Failure("TrOCR failed: ${e.message}", e)
        }

    override fun close() {
        encoder.close()
        decoder.close()
    }

    /** The line squeezed into a square, planes in red, green, blue order, scaled to -1..1. */
    private fun pixels(line: PixelImage): OnnxTensor {
        val image = SmoothResize.resize(line, SIDE, SIDE, kernel)
        val plane = SIDE * SIDE
        val values = FloatArray(3 * plane)
        for (i in 0 until plane) {
            values[i] = image.red(i) / 127.5f - 1f
            values[plane + i] = image.green(i) / 127.5f - 1f
            values[2 * plane + i] = image.blue(i) / 127.5f - 1f
        }

        return OnnxTensor.createTensor(env, FloatBuffer.wrap(values), longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong()))
    }

    private fun writeWithoutCache(hidden: OnnxTensor): List<Int> {
        val written = ArrayList<Long>()
        written.add(startId)
        while (written.size <= MAX_TOKENS) {
            val next =
                idsTensor(written.toLongArray()).use { ids ->
                    decoder.run(mapOf(INPUT to ids, HIDDEN to hidden)).use { mostLikely(it) }
                }
            if (next == END_ID) {
                break
            }

            written.add(next.toLong())
        }

        return written.drop(1).map { it.toInt() }
    }

    private fun writeWithCache(hidden: OnnxTensor): List<Int> {
        val written = ArrayList<Int>()
        val cacheInputs = decoder.inputNames.filter { it.startsWith(PAST) }
        val empty = cacheInputs.associateWith { emptyCache(it) }
        val results = ArrayList<OrtSession.Result>()
        try {
            var cache: Map<String, OnnxTensor> = empty
            var next = startId
            for (step in 0 until MAX_TOKENS) {
                val result = step(next, step > 0, hidden, cache)
                results.add(result)
                // The first step also returns the cache of the image, which later steps leave out.
                cache =
                    cacheInputs.associateWith { name ->
                        if (step > 0 && ENCODER_PART in name) {
                            cache.getValue(name)
                        } else {
                            result.get(name.replace(PAST, PRESENT)).get() as OnnxTensor
                        }
                    }

                val id = mostLikely(result)
                if (id == END_ID) {
                    break
                }

                written.add(id)
                next = id.toLong()
            }
        } finally {
            results.forEach { it.close() }
            empty.values.forEach { it.close() }
        }

        return written
    }

    private fun step(id: Long, useCache: Boolean, hidden: OnnxTensor, cache: Map<String, OnnxTensor>): OrtSession.Result =
        idsTensor(longArrayOf(id)).use { ids ->
            OnnxTensor.createTensor(env, booleanArrayOf(useCache)).use { flag ->
                val inputs = HashMap<String, OnnxTensor>(cache)
                inputs[INPUT] = ids
                inputs[HIDDEN] = hidden
                inputs[USE_CACHE] = flag
                decoder.run(inputs)
            }
        }

    /** A cache with no positions yet: `[1, heads, 0, head size]`, the sizes as the model declares them. */
    private fun emptyCache(name: String): OnnxTensor {
        val shape = (decoder.inputInfo.getValue(name).info as TensorInfo).shape
        return OnnxTensor.createTensor(env, FloatBuffer.allocate(0), longArrayOf(1, shape[1], 0, shape[3]))
    }

    private fun idsTensor(ids: LongArray): OnnxTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong()))

    /** The most likely id at the last position of the logits `[1, positions, vocabulary]`. */
    private fun mostLikely(result: OrtSession.Result): Int {
        val logits = result.get("logits").get() as OnnxTensor
        val vocabulary = logits.info.shape.last().toInt()
        val values = logits.floatBuffer
        val base = values.limit() - vocabulary
        var best = 0
        for (id in 1 until vocabulary) {
            if (values.get(base + id) > values.get(base + best)) {
                best = id
            }
        }

        return best
    }

    private companion object {
        const val SIDE = 384
        const val MAX_TOKENS = 128
        const val END_ID = 2
        const val INPUT = "input_ids"
        const val HIDDEN = "encoder_hidden_states"
        const val USE_CACHE = "use_cache_branch"
        const val PAST = "past_key_values"
        const val PRESENT = "present"
        const val ENCODER_PART = ".encoder."
    }
}
