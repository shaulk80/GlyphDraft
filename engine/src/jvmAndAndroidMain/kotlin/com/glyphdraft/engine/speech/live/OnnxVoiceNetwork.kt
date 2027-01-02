package com.glyphdraft.engine.speech.live

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.core.map
import com.glyphdraft.engine.ocr.OrtSessions
import com.glyphdraft.engine.speech.AudioSamples
import java.nio.FloatBuffer
import java.nio.file.Path

/** [VoiceNetwork] on ONNX Runtime: Silero VAD. It gets each block with the end of the one before, and its own state. */
internal class OnnxVoiceNetwork private constructor(private val session: OrtSession) : VoiceNetwork {
    private val env = OrtEnvironment.getEnvironment()
    private val input = FloatArray(CONTEXT + VoiceNetwork.BLOCK)
    private val memory = FloatArray(LAYERS * STATE_SIZE)

    override fun probability(block: FloatArray): Outcome<Float> {
        input.copyInto(input, 0, VoiceNetwork.BLOCK, input.size)
        block.copyInto(input, CONTEXT)

        return try {
            Outcome.Success(run())
        } catch (e: OrtException) {
            Outcome.Failure(ModelProblem.Failed(e.detail), e)
        }
    }

    private fun run(): Float =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(input), longArrayOf(1, input.size.toLong())).use { sound ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(memory), longArrayOf(LAYERS.toLong(), 1, STATE_SIZE.toLong())).use { before ->
                OnnxTensor.createTensor(env, longArrayOf(AudioSamples.SAMPLE_RATE.toLong())).use { rate ->
                    session.run(mapOf("input" to sound, "state" to before, "sr" to rate)).use { output ->
                        (output.get(1) as OnnxTensor).floatBuffer.get(memory)

                        (output.get(0) as OnnxTensor).floatBuffer.get(0)
                    }
                }
            }
        }

    override fun close() {
        session.close()
    }

    companion object {
        private const val CONTEXT = 64
        private const val LAYERS = 2
        private const val STATE_SIZE = 128

        fun open(model: Path): Outcome<OnnxVoiceNetwork> = OrtSessions.open(model, threads = 1).map { OnnxVoiceNetwork(it) }
    }
}
