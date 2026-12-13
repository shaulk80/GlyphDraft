package com.glyphdraft.engine.online

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.Signals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The file the tests of the online recognizers name; their decoder does not open it. */
internal val INPUT = AudioInput("speech.wav", null) { Outcome.Failure("The test reads no file.") }

private const val BLOCK = 40_000

/** A sound that is not silence, [seconds] long. */
internal fun tone(seconds: Int): FloatArray = Signals.tone(AudioSamples.SAMPLE_RATE, 250.0, AudioSamples.SAMPLE_RATE * seconds)

/** A decoder that gives [audio] in blocks, whatever file it is asked to open. */
internal fun decoderOf(audio: FloatArray) =
    object : AudioDecoder {
        override fun open(audio: AudioInput): Outcome<AudioSamples> = Outcome.Success(samples())

        private fun samples() =
            object : AudioSamples {
                private var at = 0

                override val duration: Duration = (audio.size / AudioSamples.SAMPLE_RATE).seconds

                override fun read(): Outcome<FloatArray> {
                    val block = audio.copyOfRange(at, minOf(audio.size, at + BLOCK))
                    at += block.size

                    return Outcome.Success(block)
                }

                override fun close() = Unit
            }
    }
