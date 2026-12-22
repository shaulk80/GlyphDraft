package com.glyphdraft.app

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.settings.PackedTexts

/**
 * Hands the user's work to the system when the app goes to the background, and gets it back when the system has closed the
 * app since. The system holds it in memory: nothing is written to a file, and it is gone when the user closes the app.
 */
class WorkKeeper(private val handle: SavedStateHandle, private val log: (String, Throwable?) -> Unit) {
    /** The work from before the system closed the app; null on a start by the user. */
    fun kept(): Map<String, String>? {
        val packed = handle.get<Bundle>(WORK)?.getByteArray(TEXTS) ?: return null
        return when (val texts = PackedTexts.unpack(packed)) {
            is Outcome.Success -> {
                log("work: brought back after the system closed the app", null)
                texts.value
            }
            is Outcome.Failure -> {
                log("work: ${texts.message}", texts.cause)
                null
            }
        }
    }

    /** From now on [work] is asked each time the app goes to the background. */
    fun keep(work: () -> Map<String, String>) {
        handle.setSavedStateProvider(WORK) { bundleOf(work()) }
    }

    private fun bundleOf(work: Map<String, String>): Bundle {
        val bundle = Bundle()
        when (val packed = PackedTexts.pack(work)) {
            is Outcome.Success -> bundle.putByteArray(TEXTS, packed.value)
            is Outcome.Failure -> log("work: not kept for the background. ${packed.message}", packed.cause)
        }
        return bundle
    }

    private companion object {
        const val WORK = "work"
        const val TEXTS = "texts"
    }
}
