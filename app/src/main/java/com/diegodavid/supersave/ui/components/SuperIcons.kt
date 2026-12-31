package com.diegodavid.supersave.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's icons, drawn as rounded 2 dp lines on a 24 dp grid. Use with Icon(), which tints them. */
object SuperIcons {
    val Back by icon("M19 12H5 M11 6L5 12L11 18", mirror = true)
    val ChevronRight by icon("M9 6L15 12L9 18", mirror = true)
    val ChevronDown by icon("M6 9L12 15L18 9")
    val Check by icon("M5 12.5L10 17.5L19 7")
    val Plus by icon("M12 5V19 M5 12H19")
    val Info by icon("M12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3 M12 11V16.5 M12 7.5V7.6")
    /** Getting tight: a gauge near its end. */
    val Gauge by icon("M4 17A9 9 0 1 1 20 17 M12 14L7.5 10.5")
    /** Over the budget: a line that goes past a limit. */
    val Over by icon("M12 4V13 M12 17.5V17.6 M12 21A9 9 0 1 0 12 3A9 9 0 1 0 12 21")
    /** Savings: money dropping into a box. */
    val Savings by icon("M12 3V12 M8 8.5L12 12.5L16 8.5 M4 12V18A2 2 0 0 0 6 20H18A2 2 0 0 0 20 18V12")
    /** Going up. */
    val Up by icon("M12 19V5 M6 11L12 5L18 11")
    /** Going down. */
    val Down by icon("M12 5V19 M6 13L12 19L18 13")
    /** A cost spread over several weeks. */
    val Spread by icon("M4 6H20 M4 12H9 M11.5 12H14.5 M17 12H20 M4 18H6 M9 18H11 M14 18H16 M19 18H20")
    /** Something bought. */
    val Receipt by icon("M6 3H18V21L15 19L12 21L9 19L6 21Z M9.5 8H14.5 M9.5 12H14.5")
    val Calendar by icon("M5 6H19V20H5Z M5 10.5H19 M9 3.5V7 M15 3.5V7")
    /** Something that comes back every month. */
    val Repeat by icon("M4 11A8 8 0 0 1 18 7L20 9 M20 4V9H15 M20 13A8 8 0 0 1 6 17L4 15 M4 20V15H9")
    val Wallet by icon("M4 7H18A2 2 0 0 1 20 9V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4H16 M16 13.5V13.6")
    val Settings by icon("M4 8H13 M18 8H20 M4 16H6 M11 16H20 M15.5 5.5A2.5 2.5 0 1 0 15.5 10.5A2.5 2.5 0 1 0 15.5 5.5 M8.5 13.5A2.5 2.5 0 1 0 8.5 18.5A2.5 2.5 0 1 0 8.5 13.5")

    private fun icon(path: String, mirror: Boolean = false) = lazy {
        ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
            autoMirror = mirror,
        ).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
}
