package com.glyphdraft.engine.translation

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import com.glyphdraft.engine.onnx.MergedDecoderRun
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ensureActive

/** Merged decoder with a key/value cache ([MergedDecoderRun]), fed one id per step. */
internal class CachedGreedyDecoder(
    private val decoder: OrtSession,
    private val config: MarianConfig,
) : GreedyDecoder {
    private val cacheNames = MergedDecoderRun.cacheNames(config.layers)

    override fun decode(hidden: OnnxTensor, mask: OnnxTensor, maxNewTokens: Int, context: CoroutineContext): IntArray {
        val generated = ArrayList<Int>()
        newRun(hidden, mask).use { run ->
            var next = config.startId
            for (step in 0 until maxNewTokens) {
                context.ensureActive()
                next = mostLikelyLast(run.step(longArrayOf(next.toLong())), config.padId)
                if (next == config.endId) {
                    break
                }

                generated.add(next)
            }
        }

        return generated.toIntArray()
    }

    private fun newRun(hidden: OnnxTensor, mask: OnnxTensor): MergedDecoderRun =
        MergedDecoderRun(
            decoder = decoder,
            fixedInputs = mapOf(HIDDEN to hidden, ENCODER_MASK to mask),
            cacheNames = cacheNames,
            heads = { config.heads.toLong() },
            headSize = { config.headSize.toLong() },
        )

    private companion object {
        const val HIDDEN = "encoder_hidden_states"
        const val ENCODER_MASK = "encoder_attention_mask"
    }
}
