package spike

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.nio.file.Path
import kotlin.math.log10
import kotlin.math.max

/** 0.1 s, the step in which everything here looks at the sound. */
const val FRAME = 1600
const val FRAMES_PER_SECOND = 10

fun seconds(frames: Int): Double = frames.toDouble() / FRAMES_PER_SECOND

/** For every frame of a whole audio whether it sounds (speech for the voice detector). */
class Timeline(val sounding: BooleanArray) {
    fun count(from: Int, to: Int): Int = (from until minOf(to, sounding.size)).count { sounding[it] }
}

/** The loudness of every frame in decibels below full scale. */
fun levelsOf(samples: FloatArray): FloatArray =
    FloatArray(samples.size / FRAME) { frame ->
        var sum = 0.0
        for (i in frame * FRAME until (frame + 1) * FRAME) {
            sum += samples[i] * samples[i]
        }

        max(-100.0, 10 * log10(sum / FRAME)).toFloat()
    }

/** The product's rule (SpeechSegmenter): quiet is 20 dB below the loudest frame so far, between -55 and -40 dB. */
fun levelTimeline(levels: FloatArray): Timeline {
    var loudest = -100f

    return Timeline(
        BooleanArray(levels.size) {
            loudest = max(loudest, levels[it])
            levels[it] >= (loudest - 20f).coerceIn(-55f, -40f)
        },
    )
}

/** Silero VAD: a probability of speech for every 512 samples, with a state that goes along. */
class SileroVad(model: Path) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession =
        env.createSession(
            model.toString(),
            OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(1)
                setInterOpNumThreads(1)
            },
        )

    fun probabilities(samples: FloatArray): FloatArray {
        var state = FloatArray(2 * 128)
        val input = FloatArray(CONTEXT + BLOCK)
        val rate = OnnxTensor.createTensor(env, longArrayOf(16_000))
        val result = FloatArray(samples.size / BLOCK)
        for (block in result.indices) {
            input.copyInto(input, 0, BLOCK, BLOCK + CONTEXT)
            samples.copyInto(input, CONTEXT, block * BLOCK, (block + 1) * BLOCK)
            val sound = OnnxTensor.createTensor(env, FloatBuffer.wrap(input), longArrayOf(1, input.size.toLong()))
            val before = OnnxTensor.createTensor(env, FloatBuffer.wrap(state), longArrayOf(2, 1, 128))
            session.run(mapOf("input" to sound, "state" to before, "sr" to rate)).use { output ->
                result[block] = (output.get(0) as OnnxTensor).floatBuffer.get(0)
                val after = FloatArray(state.size)
                (output.get(1) as OnnxTensor).floatBuffer.get(after)
                state = after
            }
            sound.close()
            before.close()
        }
        rate.close()

        return result
    }

    /** Speech starts at a probability of 0.5 and ends below 0.35, as in Silero's own code. */
    fun timeline(samples: FloatArray): Timeline {
        val probabilities = probabilities(samples)
        val sounding = BooleanArray(samples.size / FRAME)
        var speaking = false
        for ((block, probability) in probabilities.withIndex()) {
            speaking = probability >= if (speaking) 0.35f else 0.5f
            val frame = ((block + 1) * BLOCK - 1) / FRAME
            if (speaking && frame < sounding.size) {
                sounding[frame] = true
            }
        }

        return Timeline(sounding)
    }

    override fun close() = session.close()

    companion object {
        const val BLOCK = 512
        private const val CONTEXT = 64
    }
}
