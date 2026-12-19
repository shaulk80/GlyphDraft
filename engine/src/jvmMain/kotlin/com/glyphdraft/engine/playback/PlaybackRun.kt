package com.glyphdraft.engine.playback

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.PcmBlock
import com.glyphdraft.engine.speech.PcmSource
import com.glyphdraft.engine.speech.floatsToPcm16
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The sound of a file from one place ([from]) on its way to the [output]: until the user pauses or goes elsewhere. */
internal class PlaybackRun(
    private val source: PcmSource,
    private val output: SoundOutput,
    private val from: Duration,
) : AutoCloseable {
    private var line: SoundLine? = null
    private var sampleRate = 0
    private var pending = ByteArray(0)
    private var written = 0

    /** The place in the file that is heard now. */
    val position: Duration
        get() {
            val played = line?.framesPlayed ?: return from
            return from + (played.toDouble() / sampleRate).seconds
        }

    /** Hands on what there is room for. Success with false when the file is over and was heard to its end. */
    fun advance(): Outcome<Boolean> {
        while (true) {
            if (written < pending.size) {
                val count = line?.write(pending, written) ?: 0
                if (count == 0) {
                    return Outcome.Success(true)
                }

                written += count
                continue
            }

            val block =
                when (val read = source.read()) {
                    is Outcome.Failure -> return read
                    is Outcome.Success -> read.value
                }
            if (block == null) {
                line?.drain()
                return Outcome.Success(false)
            }

            val taken = take(block)
            if (taken is Outcome.Failure) {
                return taken
            }
        }
    }

    override fun close() {
        line?.close()
        source.close()
    }

    /** Makes [block] the next sound to write. The first one tells what line is needed; the others of a file are like it. */
    private fun take(block: PcmBlock): Outcome<Unit> {
        // A sound output need not have more than two channels.
        val mixed = block.channels > 2
        pending = floatsToPcm16(if (mixed) block.mono() else block.samples)
        written = 0
        if (line != null) {
            return Outcome.Success(Unit)
        }

        sampleRate = block.sampleRate
        return output.open(sampleRate, if (mixed) 1 else block.channels).map { line = it }
    }
}
