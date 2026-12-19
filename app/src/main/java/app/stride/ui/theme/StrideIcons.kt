package app.stride.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Stride's own line icons, drawn on a 24-unit grid with round caps (the same paths as the design
 * canvas). Stroked paths are tinted by Icon(); "fill" paths are solid.
 */
object StrideIcons {
    val Home = icon("home", stroke("M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"))
    val Map = icon("map", stroke("M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2z"), stroke("M9 4v14M15 6v14"))
    val Record = icon("record", stroke(circle(12f, 12f, 8f)), fill(circle(12f, 12f, 3.5f)))
    val Target = icon("target", stroke(circle(12f, 12f, 8.5f)), stroke(circle(12f, 12f, 4.5f)), fill(circle(12f, 12f, 1.6f)))
    val You = icon("you", stroke(circle(12f, 8f, 4f)), stroke("M4 21c1-4 4-6 8-6s7 2 8 6"))
    val Search = icon("search", stroke(circle(11f, 11f, 7f)), stroke("M20 20l-4-4"))
    val Bolt = icon("bolt", stroke("M13 2 4 14h7l-1 8 9-12h-7z"))
    val ArrowRight = icon("arrow-right", stroke("M5 12h14M13 6l6 6-6 6"))
    val Back = icon("back", stroke("M15 5l-7 7 7 7"))
    val Layers = icon("layers", stroke("M12 3 2 8l10 5 10-5z"), stroke("M2 13l10 5 10-5"))
    val Settings = icon(
        "settings",
        stroke(circle(12f, 12f, 3f)),
        stroke("M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9 7 7M17 17l2.1 2.1M4.9 19.1 7 17M17 7l2.1-2.1"),
    )
    val Locate = icon(
        "locate",
        stroke(circle(12f, 12f, 7f)),
        fill(circle(12f, 12f, 2.5f)),
        stroke("M12 2v3M12 19v3M2 12h3M19 12h3"),
    )
    val Plus = icon("plus", stroke("M12 5v14M5 12h14"))
    val Route = icon("route", stroke("M5 19c0-6 14-4 14-12"), stroke(circle(5f, 19f, 2f)), stroke(circle(19f, 5f, 2f)))
    val Pulse = icon("pulse", stroke("M3 12h4l2-5 4 10 2-5h6"))
    val Play = icon("play", fill("M7 4.5v15a1 1 0 0 0 1.5.9l12-7.5a1 1 0 0 0 0-1.8l-12-7.5A1 1 0 0 0 7 4.5z"))
    val Pause = icon("pause", fill("M7.4 4.5h1.4a1.4 1.4 0 0 1 1.4 1.4v12.2a1.4 1.4 0 0 1-1.4 1.4H7.4A1.4 1.4 0 0 1 6 18.1V5.9a1.4 1.4 0 0 1 1.4-1.4zM15.2 4.5h1.4A1.4 1.4 0 0 1 18 5.9v12.2a1.4 1.4 0 0 1-1.4 1.4h-1.4a1.4 1.4 0 0 1-1.4-1.4V5.9a1.4 1.4 0 0 1 1.4-1.4z"))
    val Stop = icon("stop", fill("M8 5h8a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z"))
    val Flag = icon("flag", stroke("M5 21V4M5 4h11l-2 4 2 4H5"))
    val Speaker = icon("speaker", stroke("M4 9h4l5-4v14l-5-4H4z"), stroke("M16.5 8.5a5 5 0 0 1 0 7M19 6a8.5 8.5 0 0 1 0 12"))
    val Lock = icon("lock", stroke("M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z"), stroke("M8 11V7a4 4 0 0 1 8 0v4"))
    val Camera = icon("camera", stroke("M4 8h4l2-3h4l2 3h4v11H4z"), stroke(circle(12f, 13f, 3.5f)))
    val Check = icon("check", stroke("M5 12.5l4.5 4.5L19 7.5"))
    val Star = icon("star", fill("M12 2l2.9 6.3 6.9.7-5.2 4.6 1.5 6.8L12 17l-6.1 3.4 1.5-6.8L2.2 9l6.9-.7z"))
    val Mic = icon("mic", stroke("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z"), stroke("M5 11a7 7 0 0 0 14 0M12 18v3"))
    val Bookmark = icon("bookmark", stroke("M6 3h12v18l-6-4-6 4z"))
    val Pencil = icon("pencil", stroke("M4 20l4-1L19 8l-3-3L5 16z"))
    val Mountain = icon("mountain", stroke("M3 20l6-10 4 6 3-4 5 8z"))
    val Clock = icon("clock", stroke(circle(12f, 12f, 8f)), stroke("M12 7v5l3 2"))
    val TrendUp = icon("trend-up", stroke("M6 15l6-6 6 6"))
    val Wave = icon("wave", stroke("M4 17c3 0 4-10 8-10s5 10 8 10"))
}

private class IconPath(val data: String, val filled: Boolean)

private fun stroke(d: String) = IconPath(d, filled = false)
private fun fill(d: String) = IconPath(d, filled = true)

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

private fun icon(name: String, vararg paths: IconPath): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { p ->
            addPath(
                pathData = addPathNodes(p.data),
                fill = if (p.filled) SolidColor(Color.Black) else null,
                stroke = if (p.filled) null else SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
