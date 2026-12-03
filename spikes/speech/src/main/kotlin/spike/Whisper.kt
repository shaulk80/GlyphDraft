package spike

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.exp
import kotlin.math.ln

private const val MAX_NEW_TOKENS = 224

/** What one window gave. Times are wall time in milliseconds; [meanLogProbability] is that of the chosen tokens. */
class Window(
    val language: String,
    val text: String,
    val tokens: Int,
    val noSpeech: Double,
    val meanLogProbability: Double,
    val melMs: Long,
    val encodeMs: Long,
    val decodeMs: Long,
)

/** Greedy Whisper on the Optimum export: encoder, then the merged decoder with its key/value cache. */
class Whisper(folder: File, threads: Int) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val encoder =
        session(File(folder, "encoder_model.onnx").takeIf { it.exists() } ?: File(folder, "encoder_model_quantized.onnx"), threads)
    private val decoder = session(File(folder, "decoder_model_merged_quantized.onnx"), threads)
    private val tokens = Tokens(folder)
    private val cacheNames = decoder.inputNames.filter { it.startsWith("past_key_values.") }

    private fun session(file: File, threads: Int): OrtSession =
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(threads)
            // ARENA=0: memory is given back after each run instead of being kept for the next.
            if (System.getenv("ARENA") == "0") {
                options.setCPUArenaAllocator(false)
                options.setMemoryPatternOptimization(false)
            }

            // PREPACK=0: weights are not copied into a faster layout.
            if (System.getenv("PREPACK") == "0") {
                options.addConfigEntry("session.disable_prepacking", "1")
            }

            // A full precision encoder beside the int8 decoder is used when the folder has one.
            env.createSession(file.path, options)
        }

    /** Reads the window starting at [offset]. With [language] null the model's own guess is used. */
    fun read(samples: FloatArray, language: String?, offset: Int = 0): Window {
        var mark = System.nanoTime()
        fun lap(): Long = ((System.nanoTime() - mark) / 1_000_000).also { mark = System.nanoTime() }

        val mel = Mel.of(samples, offset)
        val melMs = lap()
        val shape = longArrayOf(1, Mel.BINS.toLong(), Mel.FRAMES.toLong())
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(mel), shape).use { features ->
            encoder.run(mapOf("input_features" to features)).use { encoded ->
                val encodeMs = lap()
                val hidden = encoded.get(0) as OnnxTensor
                stage("encoder")
                val (detected, noSpeech) = detect(hidden)
                stage("first decoder step")
                val spoken = language ?: detected
                val prompt = longArrayOf(
                    tokens.start.toLong(),
                    tokens.languages.getValue(spoken).toLong(),
                    tokens.transcribe.toLong(),
                    tokens.noTimestamps.toLong(),
                )
                val (ids, logProbability) = greedy(hidden, prompt)
                stage("all tokens")
                Window(detected, tokens.text(ids), ids.size, noSpeech, logProbability, melMs, encodeMs, lap())
            }
        }
    }

    /** STAGES=1: the peak memory reached after each stage of a window. */
    private fun stage(name: String) {
        if (System.getenv("STAGES") == "1") {
            println("after $name: peak ${peakMegabytes()} MB")
        }
    }

    /** One decoder step after the start id: the most likely language token, and the probability of "no speech". */
    private fun detect(hidden: OnnxTensor): Pair<String, Double> =
        step(hidden, longArrayOf(tokens.start.toLong()), emptyMap(), false).use { result ->
            val logits = lastLogits(result)
            val language = tokens.languages.entries.maxBy { logits[it.value] }.key
            language to probability(logits, tokens.noSpeech)
        }

    private fun greedy(hidden: OnnxTensor, prompt: LongArray): Pair<List<Int>, Double> {
        val generated = ArrayList<Int>()
        var sum = 0.0
        val first = step(hidden, prompt, emptyMap(), false)
        var latest: OrtSession.Result? = null
        try {
            var result = first
            while (generated.size < MAX_NEW_TOKENS) {
                val logits = lastLogits(result)
                tokens.suppressed.forEach { logits[it] = Float.NEGATIVE_INFINITY }
                if (generated.isEmpty()) {
                    tokens.suppressedFirst.forEach { logits[it] = Float.NEGATIVE_INFINITY }
                }

                // Without timestamps: nothing from the "no timestamps" id on may be written.
                for (id in tokens.noTimestamps until logits.size) {
                    logits[id] = Float.NEGATIVE_INFINITY
                }

                var next = 0
                for (id in logits.indices) {
                    if (logits[id] > logits[next]) {
                        next = id
                    }
                }

                sum += ln(probability(logits, next))
                if (next == tokens.end) {
                    break
                }

                generated.add(next)
                val cache = cacheNames.associateWith { name ->
                    // The encoder part of the cache is only returned filled by the first step.
                    val source = if (".encoder." in name) first else result
                    source.get(name.replace("past_key_values", "present")).get() as OnnxTensor
                }
                val following = step(hidden, longArrayOf(next.toLong()), cache, true)
                latest?.close()
                latest = following
                result = following
            }
        } finally {
            latest?.close()
            first.close()
        }

        return generated to sum / (generated.size + 1)
    }

    private fun step(hidden: OnnxTensor, ids: LongArray, cache: Map<String, OnnxTensor>, useCache: Boolean): OrtSession.Result {
        OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong())).use { input ->
            OnnxTensor.createTensor(env, booleanArrayOf(useCache)).use { branch ->
                val empty = if (useCache) emptyMap() else cacheNames.associateWith { emptyCache(it) }
                try {
                    val inputs = HashMap<String, OnnxTensor>(cache + empty)
                    inputs["input_ids"] = input
                    inputs["encoder_hidden_states"] = hidden
                    inputs["use_cache_branch"] = branch
                    return decoder.run(inputs)
                } finally {
                    empty.values.forEach { it.close() }
                }
            }
        }
    }

    /** Zero positions, heads and head size as the graph declares them. */
    private fun emptyCache(name: String): OnnxTensor {
        val declared = (decoder.inputInfo.getValue(name).info as ai.onnxruntime.TensorInfo).shape
        return OnnxTensor.createTensor(env, FloatBuffer.allocate(0), longArrayOf(1, declared[1], 0, declared[3]))
    }

    private fun lastLogits(result: OrtSession.Result): FloatArray {
        val tensor = result.get("logits").get() as OnnxTensor
        val (_, length, size) = tensor.info.shape.map { it.toInt() }
        val out = FloatArray(size)
        val buffer = tensor.floatBuffer
        buffer.position((length - 1) * size)
        buffer.get(out)
        return out
    }

    private fun probability(logits: FloatArray, id: Int): Double {
        var highest = Float.NEGATIVE_INFINITY
        for (value in logits) {
            if (value > highest) {
                highest = value
            }
        }

        var total = 0.0
        for (value in logits) {
            total += exp((value - highest).toDouble())
        }

        return exp((logits[id] - highest).toDouble()) / total
    }

    override fun close() {
        encoder.close()
        decoder.close()
    }
}
