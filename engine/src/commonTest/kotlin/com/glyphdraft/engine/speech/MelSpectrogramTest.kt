package com.glyphdraft.engine.speech

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MelSpectrogramTest {
    @Test
    fun theSpectrumIsThatOfAPlainDft() {
        val size = PowerSpectrum.SIZE
        // A signal with no symmetry that a wrong butterfly could hide behind.
        val frame = DoubleArray(size) { sin(it * 0.37) + 0.5 * cos(it * it * 0.011) + it % 7 * 0.1 }
        val power = DoubleArray(PowerSpectrum.BINS)

        PowerSpectrum().of(frame, power)

        for (k in power.indices) {
            var re = 0.0
            var im = 0.0
            for (j in 0 until size) {
                re += frame[j] * cos(2 * PI * k * j / size)
                im -= frame[j] * sin(2 * PI * k * j / size)
            }

            assertEquals(re * re + im * im, power[k], 1e-6 * (1 + power[k]), "bin $k")
        }
    }

    @Test
    fun silenceGivesTheSameLowValueEverywhere() {
        val features = MelSpectrogram.of(FloatArray(1_000))

        assertEquals(MelSpectrogram.BINS * MelSpectrogram.FRAMES, features.size)
        // log10 of the smallest power is -10, which the scaling turns into (-10 + 4) / 4.
        assertTrue(features.all { abs(it + 1.5f) < 1e-6f })
    }

    @Test
    fun aToneIsLoudestInTheBinOfItsPitchAndOnlyWhereItSounds() {
        // The mel bins of the Slaney scale that are centred nearest to these pitches.
        val cases = mapOf(500.0 to 12, 1_000.0 to 26, 4_000.0 to 62)

        for ((hertz, bin) in cases) {
            val features = MelSpectrogram.of(Signals.tone(AudioSamples.SAMPLE_RATE, hertz, samples = AudioSamples.SAMPLE_RATE))

            val atHalfASecond = (0 until MelSpectrogram.BINS).maxBy { features[it * MelSpectrogram.FRAMES + 50] }
            assertTrue(abs(atHalfASecond - bin) <= 1, "$hertz Hz is loudest in bin $atHalfASecond, expected $bin")
            // Ten seconds in, long after the tone ended.
            assertTrue(features[atHalfASecond * MelSpectrogram.FRAMES + 1_000] < features[atHalfASecond * MelSpectrogram.FRAMES + 50])
        }
    }

    @Test
    fun theValuesSpanAtMostTwo() {
        val features = MelSpectrogram.of(Signals.tone(AudioSamples.SAMPLE_RATE, 440.0, samples = 2 * AudioSamples.SAMPLE_RATE))

        // Eight in log10 below the highest, divided by four.
        assertEquals(2f, features.max() - features.min(), 1e-5f)
    }
}
