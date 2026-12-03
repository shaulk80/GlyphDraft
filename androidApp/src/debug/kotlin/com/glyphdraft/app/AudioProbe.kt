package com.glyphdraft.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.AndroidAudioDecoder
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.fileAudioInput
import java.io.File
import kotlin.math.sqrt

/**
 * Debug builds only (it lives in `src/debug`, so no release APK has it). Starts with the process; when the app's files
 * folder has `audio-probe.txt`, decodes every file named there (one per line, relative to the files folder) and logs, to
 * logcat tag `GlyphDraftProbe`, what came out: length, level, the frequency of a clean tone and the time it took.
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
        }

        return true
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
    }
}
