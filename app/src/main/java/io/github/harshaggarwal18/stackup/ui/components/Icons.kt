package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The canvas icon set: one stroke style (2.4 on a 24 grid, round caps), drawn from the same
 * path data as the design so screens match it exactly. No icon library dependency.
 */
object StackIcons {
    private fun stroke(name: String, vararg paths: String, width: Float = 2.4f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun filled(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()

    val Today by lazy { stroke("today", "M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z", width = 2.2f) }
    val Routines by lazy { stroke("routines", "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01", width = 2.2f) }
    val History by lazy { stroke("history", "M3 12a9 9 0 1 0 3-6.7M3 4v4h4M12 7v5l3 2", width = 2.2f) }
    val Progress by lazy { stroke("progress", "M5 20V11M12 20V5M19 20v-6", width = 2.2f) }
    val Settings by lazy {
        stroke("settings", "M4 7h9M17 7h3M4 17h3M11 17h9", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0", width = 2.2f)
    }
    val Back by lazy { stroke("back", "M19 12H5M11 6l-6 6 6 6") }
    val Close by lazy { stroke("close", "M6 6l12 12M18 6 6 18") }
    val Plus by lazy { stroke("plus", "M12 5v14M5 12h14") }
    val Check by lazy { stroke("check", "m5 12 5 5 9-10") }
    val ChevronRight by lazy { stroke("chevron_right", "m9 6 6 6-6 6") }
    val ChevronDown by lazy { stroke("chevron_down", "m6 9 6 6 6-6") }
    val ArrowRight by lazy { stroke("arrow_right", "M5 12h14M13 6l6 6-6 6") }
    val Search by lazy { stroke("search", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-4-4") }
    val Trophy by lazy { stroke("trophy", "M8 4h8v5a4 4 0 0 1-8 0zM8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4M12 13v4M8 20h8") }
    val Pencil by lazy { stroke("pencil", "M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4") }
    val Trash by lazy { stroke("trash", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3") }
    val Copy by lazy { stroke("copy", "M9 9h10v10H9zM5 15V5h10") }
    val Share by lazy { stroke("share", "M12 3v12M7 8l5-5 5 5M5 14v5h14v-5") }
    val File by lazy { stroke("file", "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8zM14 3v5h5M9 13l2 2 4-4") }
    val Paste by lazy { stroke("paste", "M9 4h6v3H9zM7 5H5v15h14V5h-2M9 13h6M9 17h4") }
    val Alert by lazy { stroke("alert", "M12 8v5M12 16.5v.5M10.3 3.9 2.6 17.5A2 2 0 0 0 4.3 20.5h15.4a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z") }
    val Lock by lazy { stroke("lock", "M7 11V8a5 5 0 0 1 10 0v3M5 11h14v10H5z") }
    val Timer by lazy { stroke("timer", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2.5 2M9 2h6") }
    val Calendar by lazy { stroke("calendar", "M4 6h16v15H4zM4 10h16M8 3v4M16 3v4") }
    val Note by lazy { stroke("note", "M5 4h14v16H5zM9 9h6M9 13h6M9 17h3") }
    val Star by lazy { stroke("star", "m12 3 2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9z") }
    val Play by lazy { filled("play", "M8 5.5v13a1 1 0 0 0 1.5.86l10.5-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5z") }
    val Pause by lazy { filled("pause", "M6 5h4v14H6zM14 5h4v14h-4z") }
    val More by lazy { filled("more", "M12 3a2 2 0 1 1 0 4 2 2 0 0 1 0-4zM12 10a2 2 0 1 1 0 4 2 2 0 0 1 0-4zM12 17a2 2 0 1 1 0 4 2 2 0 0 1 0-4z") }
    val DragHandle by lazy {
        filled(
            "drag",
            "M9 4.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6zM15 4.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6z" +
                "M9 10.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6zM15 10.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6z" +
                "M9 16.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6zM15 16.2a1.8 1.8 0 1 1 0 3.6 1.8 1.8 0 0 1 0-3.6z",
        )
    }
}
