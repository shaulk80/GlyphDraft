package com.glyphdraft.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.fit_image
import com.glyphdraft.ui.resources.picture_of
import com.glyphdraft.ui.resources.turn
import com.glyphdraft.ui.resources.turn_image
import com.glyphdraft.ui.resources.turn_image_tip
import com.glyphdraft.ui.resources.zoom_in
import com.glyphdraft.ui.resources.zoom_out
import kotlin.math.pow
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private val PreviewMargin = 12.dp

private const val QUARTER_DEGREES = 90f
private const val PERCENT = 100

/**
 * The picture of [image], to check the text against it: drag it, or zoom it with two fingers. With [wheelZooms] the
 * mouse wheel does that too, at the mouse; without it the wheel is left to the screen that the picture lies on.
 */
@Composable
internal fun ImagePane(image: ImageInput, preview: PreviewState, modifier: Modifier = Modifier, wheelZooms: Boolean = false) {
    LaunchedEffect(preview, image.bytes) { preview.load(image) }
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        when (val picture = preview.pictureOf(image)) {
            null -> CircularProgressIndicator()
            is Outcome.Failure -> Text(textOf(picture.problem), textAlign = TextAlign.Center, modifier = Modifier.padding(PreviewMargin))
            is Outcome.Success -> PlacedPicture(image, picture.value, preview, wheelZooms)
        }
    }
}

@Composable
private fun PlacedPicture(image: ImageInput, picture: PictureSizes, preview: PreviewState, wheelZooms: Boolean) {
    val margin = with(LocalDensity.current) { PreviewMargin.toPx() }
    val description = stringResource(Res.string.picture_of, image.name)
    val gestures =
        rememberTransformableState { centroid, zoom, distance, _ ->
            preview.moveBy(image, distance)
            preview.zoomBy(image, zoom, if (centroid.isSpecified) centroid - preview.middle else Offset.Zero)
        }
    Canvas(
        Modifier
            .fillMaxSize()
            .onSizeChanged { preview.resize(it.toSize(), margin) }
            .semantics {
                contentDescription = description
                role = Role.Image
            }.pointerHoverIcon(PointerIcon.Hand)
            .transformable(gestures, canPan = { preview.canMoveBy(image, it) })
            .then(if (wheelZooms) Modifier.wheelZoom(image, preview) else Modifier),
    ) {
        val placement = preview.placementOf(image)
        drawPicture(picture, image.quarterTurns, preview.frameOf(image).fit * placement.zoom, placement.offset)
    }
}

/** One notch of the wheel is one [ZOOM_STEP]; a touchpad sends parts of it. */
private fun Modifier.wheelZoom(image: ImageInput, preview: PreviewState): Modifier =
    pointerInput(image, preview) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.first()
                val notches = change.scrollDelta.y.coerceIn(-1f, 1f)
                if (event.type == PointerEventType.Scroll && notches != 0f) {
                    preview.zoomBy(image, ZOOM_STEP.pow(-notches), change.position - preview.middle)
                    change.consume()
                }
            }
        }
    }

/** Draws [picture] around the middle, moved by [offset]. */
private fun DrawScope.drawPicture(picture: PictureSizes, quarterTurns: Int, scale: Float, offset: Offset) {
    withTransform({
        translate(center.x + offset.x, center.y + offset.y)
        rotate(quarterTurns * QUARTER_DEGREES, pivot = Offset.Zero)
    }) {
        val size = IntSize((picture.full.width * scale).roundToInt(), (picture.full.height * scale).roundToInt())
        drawImage(picture.atLeast(size.width), dstOffset = IntOffset(-size.width / 2, -size.height / 2), dstSize = size)
    }
}

/** The zoom, which says how large the image is against the whole one, and the turn, which also counts for the reading. */
@Composable
internal fun ImageTools(image: ImageInput, preview: PreviewState, canTurn: Boolean, onTurn: () -> Unit) {
    val shown = preview.shows(image)
    val percent = (preview.placementOf(image).zoom * PERCENT).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        LeftToRight(ofTexts = TextDirection.Ltr) {
            ImageTool("−", stringResource(Res.string.zoom_out), shown) { preview.zoomBy(image, 1 / ZOOM_STEP) }
            ImageTool("$percent %", stringResource(Res.string.fit_image), shown, preview::fit)
            ImageTool("+", stringResource(Res.string.zoom_in), shown) { preview.zoomBy(image, ZOOM_STEP) }
        }
        Tip(stringResource(Res.string.turn_image_tip)) {
            TextAction(
                stringResource(Res.string.turn),
                onTurn,
                enabled = canTurn,
                icon = AppIcons.Turn,
                description = stringResource(Res.string.turn_image),
            )
        }
    }
}

@Composable
private fun ImageTool(label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Tip(description) { TextAction(label, onClick, enabled = enabled, description = description) }
}
