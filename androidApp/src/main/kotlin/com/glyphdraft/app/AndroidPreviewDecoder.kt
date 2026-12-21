package com.glyphdraft.app

import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.ocr.AndroidImageDecoder
import com.glyphdraft.ui.PreviewDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "GlyphDraft"

/** Shows an image, also a photo just taken, through the [decoder] that also reads it. */
class AndroidPreviewDecoder(private val decoder: AndroidImageDecoder) : PreviewDecoder {
    override suspend fun decode(image: ImageInput): Outcome<ImageBitmap> =
        withContext(Dispatchers.Default) {
            val outcome = decoder.decodeUpright(image.bytes, MAX_SIDE).map { it.asImageBitmap() }
            if (outcome is Outcome.Failure) {
                Log.e(TAG, outcome.message, outcome.cause)
            }
            outcome
        }

    private companion object {
        /** Longer side of the picture: enough for a phone screen to show whether the text is sharp. */
        const val MAX_SIDE = 2048
    }
}
