package com.glyphdraft.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val GRID = 24f
private const val STROKE = 2f

/** The line icons of the M11 mock-up, on a grid of 24. They stand beside words, so a screen reader is told nothing of them. */
internal object AppIcons {
    val Recognize =
        icon("recognize", "M4 8V5a1 1 0 0 1 1 -1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1 -1 1h-3M8 20H5a1 1 0 0 1 -1 -1v-3M8 9.5h8M8 14.5h5")
    val Translate =
        icon(
            "translate",
            "M3 6h10M8 3.5V6M11 6c-1 4 -4 7 -7.5 8.5M5.5 9c1 2.5 3 4.5 5.5 5.5M12.5 20.5l4.25 -10l4.25 10M14 17.2h5.5",
        )
    val Image = icon("image", "M3.5 4.5h17v15h-17z" + circle(9f, 10f, 1.6f) + "M4 17.5l5 -4l3 2.5l3.5 -4l4.5 5")
    val Audio = icon("audio", "M4 10v4M8 6.5v11M12 4v16M16 7.5v9M20 10v4")
    val Open = icon("open", "M3.5 18.5v-13h6l2 2.5h8v3M3.5 18.5l3 -7.5h15l-3 7.5z")
    val Camera = icon("camera", "M4 7.5h3.5L9 5h6l1.5 2.5H20V19H4z" + circle(12f, 13f, 3.4f))
    val Copy = icon("copy", "M8.5 8.5h11.5v12h-11.5zM15.5 8.5V4.5a1 1 0 0 0 -1 -1H5a1 1 0 0 0 -1 1V15a1 1 0 0 0 1 1h3.5")
    val Save = icon("save", "M12 4v11M7.5 11l4.5 4.5l4.5 -4.5M4.5 16v3.5h15V16")
    val Clear = icon("clear", "M4.5 6.5h15M9.5 6.5V4h5v2.5M6.5 6.5l1 13.5h9l1 -13.5M10.2 10.5v6M13.8 10.5v6")
    val Stop = icon("stop", "M6 6l12 12M18 6L6 18")
    val Gear =
        icon(
            "gear",
            circle(12f, 12f, 6.4f) + circle(12f, 12f, 2.2f) +
                "M12 5.6V2.8M12 18.4v2.8M5.6 12H2.8M18.4 12h2.8M7.5 7.5L5.5 5.5M16.5 7.5l2 -2M7.5 16.5l-2 2M16.5 16.5l2 2",
        )
    val Files =
        icon("files", "M8 7.5V4.5a1 1 0 0 1 1 -1h7l4 4v9a1 1 0 0 1 -1 1h-3M4 8.5a1 1 0 0 1 1 -1h7l4 4v8a1 1 0 0 1 -1 1H5a1 1 0 0 1 -1 -1z")
    val Folder = icon("folder", "M3.5 18.5v-13h6l2 2.5h9v10.5z")
    val Again = icon("again", "M4.5 12a7.5 7.5 0 1 0 7.5 -7.5c-2.5 0 -4.5 1 -6 3M5.5 3.5v4h4")
    val Play = icon("play", "M8 5l11 7l-11 7z")
    val Pause = icon("pause", "M8.5 5v14M15.5 5v14")
    val Microphone = icon("microphone", "M12 3.5a3 3 0 0 1 3 3v5a3 3 0 0 1 -6 0v-5a3 3 0 0 1 3 -3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M8.5 21h7")
    val EndRecording = icon("end", "M7 7h10v10h-10z", isFilled = true)
    val Turn = icon("turn", "M19.5 12a7.5 7.5 0 1 1 -2.5 -5.6M19.5 3.5v4h-4")
    val Back = icon("back", "M19 12H5M11 6l-6 6l6 6", pointsBack = true)
    val Down = icon("down", "M6 9l6 6l6 -6")
    val Up = icon("up", "M6 15l6 -6l6 6")

    private fun circle(x: Float, y: Float, radius: Float): String {
        val across = 2 * radius
        return "M${x - radius} ${y}a$radius $radius 0 1 0 $across 0a$radius $radius 0 1 0 ${-across} 0"
    }

    /** An icon that [pointsBack] points to the right in a right-to-left language. */
    private fun icon(name: String, path: String, pointsBack: Boolean = false, isFilled: Boolean = false): ImageVector =
        ImageVector.Builder(name, GRID.dp, GRID.dp, GRID, GRID, autoMirror = pointsBack)
            .addPath(
                pathData = addPathNodes(path),
                // Only a mask: the place where the icon is drawn gives the colour.
                fill = if (isFilled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
}
