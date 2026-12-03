package com.glyphdraft.engine.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * One sequence written by a merged decoder with a key/value cache (the Optimum export of the `Xenova` models). The first
 * step runs with the cache branch off and returns the cache of the encoder output (kept for the whole sequence) and of
 * the first ids; every later step feeds its ids and the decoder cache of the step before.
 *
 * [fixedInputs] (the encoder output and what goes with it) are the same in every step and stay the caller's; [heads] and
 * [headSize] give the shape of an empty cache of a name.
 *
 * Memory: the decoder cache grows with every step, so the result of a step is closed as soon as the next step has read
 * it; only the first result (which owns the encoder cache) lives until [close].
 */
internal class MergedDecoderRun(
    private val decoder: OrtSession,
    private val fixedInputs: Map<String, OnnxTensor>,
    private val cacheNames: List<String>,
    heads: (String) -> Long,
    headSize: (String) -> Long,
) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()

    // At the first step the cache branch is off; the cache inputs still need the right rank, with zero positions.
    private val empty: Map<String, OnnxTensor> =
        cacheNames.associateWith { name ->
            OnnxTensor.createTensor(env, FloatBuffer.allocate(0), longArrayOf(1, heads(name), 0, headSize(name)))
        }
    private var first: OrtSession.Result? = null
    private var latest: OrtSession.Result? = null

    /** Feeds [ids] and returns the logits, shape `[1, ids.size, vocabulary]`, valid until the next step or [close]. */
    fun step(ids: LongArray): OnnxTensor {
        val result = run(ids)
        if (first == null) {
            first = result
        } else {
            latest?.close()
            latest = result
        }

        return result.get(LOGITS).get() as OnnxTensor
    }

    override fun close() {
        latest?.close()
        first?.close()
        empty.values.forEach { it.close() }
    }

    private fun run(ids: LongArray): OrtSession.Result =
        OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong())).use { input ->
            OnnxTensor.createTensor(env, booleanArrayOf(first != null)).use { useCache ->
                val inputs = HashMap<String, OnnxTensor>(fixedInputs)
                inputs.putAll(cache())
                inputs[INPUT] = input
                inputs[USE_CACHE] = useCache
                decoder.run(inputs)
            }
        }

    /** The cache inputs of the next step: empty at first; then the encoder part of step one and the latest decoder part. */
    private fun cache(): Map<String, OnnxTensor> {
        val start = first ?: return empty

        return cacheNames.associateWith { name ->
            val source = if (ENCODER_PART in name) start else latest ?: start
            source.get(name.replace(PAST, PRESENT)).get() as OnnxTensor
        }
    }

    companion object {
        private const val INPUT = "input_ids"
        private const val USE_CACHE = "use_cache_branch"
        private const val LOGITS = "logits"
        private const val PAST = "past_key_values"
        private const val PRESENT = "present"
        private const val ENCODER_PART = ".encoder."

        /** The names of the cache inputs of a decoder of [layers]: `past_key_values.<layer>.<decoder|encoder>.<key|value>`. */
        fun cacheNames(layers: Int): List<String> =
            (0 until layers).flatMap { layer ->
                listOf("decoder", "encoder").flatMap { kind ->
                    listOf("key", "value").map { part -> "$PAST.$layer.$kind.$part" }
                }
            }

        /** How many layers a decoder with these [inputs] has. */
        fun layersOf(inputs: Collection<String>): Int =
            inputs.filter { it.startsWith(PAST) }.map { it.split('.')[1] }.distinct().size
    }
}
