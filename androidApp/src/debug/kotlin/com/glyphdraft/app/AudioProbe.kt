package com.glyphdraft.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.playback.AndroidAudioPlayer
import com.glyphdraft.engine.speech.AndroidAudioDecoder
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.fileAudioInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Debug builds only (it lives in `src/debug`, so no release APK has it). Starts with the process; when the app's files
 * folder has `audio-probe.txt`, decodes every file named there (one per line, relative to the files folder) and logs, to
 * logcat tag `GlyphDraftProbe`, what came out: length, level, the frequency of a clean tone and the time it took. Then it
 * plays each file with the player of the app, with a jump, a pause and the end, and logs where the player says it is.
 */
class AudioProbe : ContentProvider() {
    private class Totals {
        var samples = 0L
        var squares = 0.0
        var crossings = 0L
        var last = 0f

        fun add(piece: FloatArray) {
            for (sample in piece) {
                squares += sample.toDouble() * sample
                if (last < 0f && sample >= 0f) {
                    crossings++
                }

                last = sample
            }

            samples += piece.size
        }
    }

    override fun onCreate(): Boolean {
        val files = context?.filesDir
        if (files == null) {
            return true
        }

        val script = File(files, SCRIPT)
        if (script.isFile) {
            val names = script.readLines().filter { it.isNotBlank() }
            Thread({ names.forEach { decode(File(files, it)) } }, "audio-probe").start()
            CoroutineScope(Dispatchers.Main).launch { names.forEach { play(File(files, it)) } }
        }

        return true
    }

    private suspend fun play(file: File) {
        val player = AndroidAudioPlayer(context ?: return) { message, cause -> log("$message $cause") }
        player.load(fileAudioInput(file))
        val opened = withTimeoutOrNull(OPEN_WAIT) { player.state.first { it.isReady || it.problem != null } }
        val length = opened?.duration
        if (length == null) {
            log("${file.name}: not played: $opened")
            player.close()
            return
        }

        player.play()
        delay(SHORT_WAIT)
        val started = player.state.value
        player.seekTo(length / 2)
        delay(SHORT_WAIT)
        val jumped = player.state.value
        player.pause()
        delay(SHORT_WAIT)
        val paused = player.state.value
        player.seekTo(length - SHORT_WAIT)
        player.play()
        val ended = withTimeoutOrNull(OPEN_WAIT) { player.state.first { !it.isPlaying } }
        log(
            "${file.name}: player $length, after $SHORT_WAIT ${started.position}, from the middle ${jumped.position}, " +
                "paused ${paused.position} ${!paused.isPlaying}, at the end ${ended?.position} ${ended?.problem}",
        )
        player.close()
    }

    private fun decode(file: File) {
        val started = SystemClock.elapsedRealtime()
        when (val opened = AndroidAudioDecoder().open(fileAudioInput(file))) {
            is Outcome.Failure -> log("${file.name}: FAILED ${opened.message}")
            is Outcome.Success -> opened.value.use { report(file.name, it, started) }
        }
    }

    private fun report(name: String, audio: AudioSamples, started: Long) {
        val totals = Totals()
        while (true) {
            when (val read = audio.read()) {
                is Outcome.Failure -> {
                    log("$name: FAILED after ${totals.samples} samples: ${read.message}")
                    return
                }
                is Outcome.Success -> {
                    if (read.value.isEmpty()) {
                        break
                    }

                    totals.add(read.value)
                }
            }
        }

        val seconds = totals.samples.toDouble() / AudioSamples.SAMPLE_RATE
        val level = sqrt(totals.squares / totals.samples.coerceAtLeast(1))
        val hertz = if (seconds > 0) totals.crossings / seconds else 0.0
        val took = (SystemClock.elapsedRealtime() - started) / MILLIS
        log("$name: %.3f s (declared %s), level %.4f, %.0f Hz, in %.2f s".format(seconds, audio.duration, level, hertz, took))
    }

    private fun log(message: String) {
        Log.i(TAG, message)
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0

    private companion object {
        const val TAG = "GlyphDraftProbe"
        const val SCRIPT = "audio-probe.txt"
        const val MILLIS = 1000.0
        val OPEN_WAIT = 10.seconds
        val SHORT_WAIT = 400.milliseconds
    }
}
