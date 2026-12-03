package spike

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

const val SAMPLE_RATE = 16_000
private const val HEADER = 44

/** A fixture clip: 16 kHz mono 16 bit PCM with the plain 44 byte header (no javax.sound: this also runs on Android). */
fun readFixtureWav(file: File): FloatArray {
    val bytes = file.readBytes()
    val data = ByteBuffer.wrap(bytes, HEADER, bytes.size - HEADER).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    return FloatArray(data.remaining()) { data.get(it) / 32768f }
}
