package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.Outcome
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem

internal const val TONE = 440.0

/** An opened audio file of these [bytes]; reading beyond [failFrom] fails. */
internal class AudioBytes(private val bytes: ByteArray, private val failFrom: Int = Int.MAX_VALUE) : AudioContent {
    var closed = false
    var bytesRead = 0L
        private set

    override fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Outcome<Int> {
        if (position + length > failFrom) {
            return Outcome.Failure("the disk is gone")
        }

        if (position >= bytes.size) {
            return Outcome.Success(AudioContent.END)
        }

        val count = minOf(length, bytes.size - position.toInt())
        bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + count)

        bytesRead += count
        return Outcome.Success(count)
    }

    override fun close() {
        closed = true
    }
}

/** A WAV file of one second of the tone, every channel the same, converted by the JDK from 16 bit. */
internal fun toneWav(rate: Int, channels: Int, encoding: AudioFormat.Encoding, bits: Int): ByteArray {
    val tone = Signals.tone(rate, TONE, rate)
    val pcm = ByteBuffer.allocate(rate * channels * Short.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    for (sample in tone) {
        repeat(channels) { pcm.putShort((sample * Short.MAX_VALUE).toInt().toShort()) }
    }

    val source = AudioFormat(rate.toFloat(), 16, channels, true, false)
    val stream = AudioInputStream(ByteArrayInputStream(pcm.array()), source, rate.toLong())
    val frameSize = channels * bits / 8
    val target = AudioFormat(encoding, rate.toFloat(), bits, channels, frameSize, rate.toFloat(), false)
    val output = ByteArrayOutputStream()
    AudioSystem.write(AudioSystem.getAudioInputStream(target, stream), AudioFileFormat.Type.WAVE, output)

    return output.toByteArray()
}
