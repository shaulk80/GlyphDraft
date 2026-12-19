package com.glyphdraft.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

internal const val LEAST_ZOOM = 0.5f
internal const val LARGEST_ZOOM = 8f

/** The [pane] that an image shows in and the [page], the image as it is turned, in pixels. [margin] is kept around the page. */
internal data class ImageFrame(val pane: Size, val page: Size, val margin: Float) {
    /** Pixels of the pane for one of the page when the whole page shows; 0 while one of the two has no size. */
    val fit: Float
        get() {
            if (pane.isEmpty() || page.isEmpty()) {
                return 0f
            }

            return min((pane.width - 2 * margin) / page.width, (pane.height - 2 * margin) / page.height).coerceAtLeast(0f)
        }

    /** How far the page can be moved from the middle, to each side, when it is [zoom] times as large as it fits. */
    fun room(zoom: Float): Size {
        val scale = fit * zoom
        return Size(
            max(0f, (page.width * scale + 2 * margin - pane.width) / 2),
            max(0f, (page.height * scale + 2 * margin - pane.height) / 2),
        )
    }
}

/**
 * How an image lies in its pane: [zoom] times as large as it fits, with its middle moved by [offset] from that of the
 * pane. An image that is larger than the pane always fills it, a smaller one stays in the middle.
 */
internal data class ImagePlacement(val zoom: Float = 1f, val offset: Offset = Offset.Zero) {
    /** Larger or smaller by [factor]; the point of the image at [around], counted from the middle of the pane, stays where it is. */
    fun zoomedBy(factor: Float, around: Offset, frame: ImageFrame): ImagePlacement {
        val newZoom = (zoom * factor).coerceIn(LEAST_ZOOM, LARGEST_ZOOM)
        return ImagePlacement(newZoom, around - (around - offset) * (newZoom / zoom)).within(frame)
    }

    fun movedBy(distance: Offset, frame: ImageFrame): ImagePlacement = copy(offset = offset + distance).within(frame)

    /** The same as far as the [frame] has room for it; the pane may be smaller than it was. */
    fun within(frame: ImageFrame): ImagePlacement {
        val room = frame.room(zoom)
        return copy(offset = Offset(offset.x.coerceIn(-room.width, room.width), offset.y.coerceIn(-room.height, room.height)))
    }
}
