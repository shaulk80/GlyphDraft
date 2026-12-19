package com.glyphdraft.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.core.valueOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decodes an image to show it. The host has it, because the decoding is the platform's. */
fun interface PreviewDecoder {
    /** [image] upright as its file says and no larger than is useful to show; how the user turned it is left to the caller. */
    suspend fun decode(image: ImageInput): Outcome<ImageBitmap>
}

/** The step of the zoom buttons, the keys and the mouse wheel. */
internal const val ZOOM_STEP = 1.25f

/** Less movement than this, in pixels, is none. */
private const val LEAST_MOVE = 0.5f

/**
 * The picture of the chosen image and how the user looks at it. It outlives the screen that shows it, so a visit to
 * Settings neither decodes the image again nor loses the place. Another image, or the same one turned, shows whole again.
 */
@Stable
internal class PreviewState(private val decoder: PreviewDecoder?) {
    private class Picture(val of: ImageInput, val outcome: Outcome<PictureSizes>)

    private class Placed(val image: ImageInput, val placement: ImagePlacement)

    private var picture: Picture? by mutableStateOf(null)
    private var placed: Placed? by mutableStateOf(null)
    private var pane by mutableStateOf(Size.Zero)
    private var margin by mutableStateOf(0f)

    /** False when the host cannot decode images: there is nothing to show then. */
    val canShow: Boolean get() = decoder != null

    /** The picture of [image], or why there is none; null until it is decoded. */
    fun pictureOf(image: ImageInput): Outcome<PictureSizes>? = picture?.takeIf { it.of.isSameFileAs(image) }?.outcome

    fun shows(image: ImageInput?): Boolean = image != null && pictureOf(image) is Outcome.Success

    suspend fun load(image: ImageInput) {
        if (decoder == null || pictureOf(image) != null) {
            return
        }

        // The old picture can be large, so it goes before the new one is made.
        picture = null
        val decoded = decoder.decode(image)
        picture = Picture(image, withContext(Dispatchers.Default) { decoded.map(PictureSizes::of) })
    }

    fun resize(newPane: Size, newMargin: Float) {
        pane = newPane
        margin = newMargin
    }

    fun frameOf(image: ImageInput): ImageFrame {
        val bitmap = pictureOf(image)?.valueOrNull()?.full
        val stored = if (bitmap == null) Size.Zero else Size(bitmap.width.toFloat(), bitmap.height.toFloat())
        val page = if (image.isSideways) Size(stored.height, stored.width) else stored
        return ImageFrame(pane, page, margin)
    }

    fun placementOf(image: ImageInput): ImagePlacement {
        val current = placed?.takeIf { it.image === image }?.placement ?: ImagePlacement()
        return current.within(frameOf(image))
    }

    /** [around] is counted from the middle of the pane. */
    fun zoomBy(image: ImageInput, factor: Float, around: Offset = Offset.Zero) {
        placed = Placed(image, placementOf(image).zoomedBy(factor, around, frameOf(image)))
    }

    fun moveBy(image: ImageInput, distance: Offset) {
        placed = Placed(image, placementOf(image).movedBy(distance, frameOf(image)))
    }

    /** False when the image is at its edge there, or fits: whatever it lies on may move instead. */
    fun canMoveBy(image: ImageInput, distance: Offset): Boolean {
        val placement = placementOf(image)
        return (placement.movedBy(distance, frameOf(image)).offset - placement.offset).getDistance() >= LEAST_MOVE
    }

    /** Shows the whole image. */
    fun fit() {
        placed = null
    }

    /** The middle of the pane, from its corner. */
    val middle: Offset get() = Offset(pane.width / 2, pane.height / 2)
}

private val ImageInput.isSideways: Boolean get() = quarterTurns % 2 == 1
