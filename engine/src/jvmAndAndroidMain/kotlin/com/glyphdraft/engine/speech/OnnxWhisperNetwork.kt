package com.glyphdraft.engine.speech

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.ocr.OrtSessions
import com.glyphdraft.engine.onnx.MergedDecoderRun
import java.nio.FloatBuffer
import java.nio.file.Path

/** [WhisperNetwork] on ONNX Runtime: the Optimum export, an encoder and a merged decoder. Both close with this. */
internal class OnnxWhisperNetwork private constructor(
    private val encoder: OrtSession,
    private val decoder: OrtSession,
) : WhisperNetwork,
    AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val cacheNames = MergedDecoderRun.cacheNames(MergedDecoderRun.layersOf(decoder.inputNames))

    override fun encode(features: FloatArray): Outcome<EncodedWindow> =
        reportingFailures {
            val shape = longArrayOf(1, MelSpectrogram.BINS.toLong(), MelSpectrogram.FRAMES.toLong())
            OnnxTensor.createTensor(env, FloatBuffer.wrap(features), shape).use { input ->
                Outcome.Success(Encoded(encoder.run(mapOf(ENCODER_INPUT to input))))
            }
        }

    override fun close() {
        encoder.close()
        decoder.close()
    }

    /** Position [index] of the shape the decoder declares for the input [name]. */
    private fun declared(name: String, index: Int): Long = (decoder.inputInfo.getValue(name).info as TensorInfo).shape[index]

    private inline fun <T> reportingFailures(run: () -> Outcome<T>): Outcome<T> =
        try {
            run()
        } catch (e: OrtException) {
            Outcome.Failure(ModelProblem.Failed(e.detail), e)
        }

    private inner class Encoded(private val output: OrtSession.Result) : EncodedWindow {
        override fun decoder(): TokenDecoder {
            val hidden = output.get(0) as OnnxTensor

            return Decoding(
                MergedDecoderRun(
                    decoder = decoder,
                    fixedInputs = mapOf(HIDDEN to hidden),
                    cacheNames = cacheNames,
                    // [batch, heads, positions, head size]
                    heads = { declared(it, 1) },
                    headSize = { declared(it, 3) },
                ),
            )
        }

        override fun close() {
            output.close()
        }
    }

    private inner class Decoding(private val run: MergedDecoderRun) : TokenDecoder {
        override fun next(ids: IntArray): Outcome<FloatArray> =
            reportingFailures {
                Outcome.Success(lastScores(run.step(LongArray(ids.size) { ids[it].toLong() })))
            }

        override fun close() {
            run.close()
        }

        private fun lastScores(logits: OnnxTensor): FloatArray {
            val vocabulary = logits.info.shape.last().toInt()
            val values = logits.floatBuffer
            values.position(values.limit() - vocabulary)
            val scores = FloatArray(vocabulary)
            values.get(scores)

            return scores
        }
    }

    companion object {
        private const val ENCODER_INPUT = "input_features"
        private const val HIDDEN = "encoder_hidden_states"

        fun open(encoder: Path, decoder: Path): Outcome<OnnxWhisperNetwork> =
            OrtSessions.open(encoder).flatMap { encoderSession ->
                when (val decoderSession = OrtSessions.open(decoder)) {
                    is Outcome.Failure -> {
                        encoderSession.close()
                        decoderSession
                    }

                    is Outcome.Success -> Outcome.Success(OnnxWhisperNetwork(encoderSession, decoderSession.value))
                }
            }
    }
}
