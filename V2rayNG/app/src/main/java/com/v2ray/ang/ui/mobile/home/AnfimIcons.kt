package com.v2ray.ang.ui.mobile.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The outline icons of the approved design (design/mockup.html), on a 24 unit grid. They are
 * built in code because their stroke width changes with selection and size.
 */
internal object AnfimIcons {
    const val HOME = "M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z"
    const val SERVER = "M6.5 4h11A2.5 2.5 0 0 1 20 6.5v2a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 8.5v-2A2.5 2.5 0 0 1 6.5 4z" +
            "M6.5 13h11a2.5 2.5 0 0 1 2.5 2.5v2a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17.5v-2A2.5 2.5 0 0 1 6.5 13z" +
            "M8 7.5h.01M8 16.5h.01"
    const val GEAR = "M10.08 4.85L10.50 2.52A9.6 9.6 0 0 1 13.50 2.52L13.92 4.85A7.4 7.4 0 0 1 15.70 5.59L17.64 4.23" +
            "A9.6 9.6 0 0 1 19.77 6.36L18.41 8.30A7.4 7.4 0 0 1 19.15 10.08L21.48 10.50A9.6 9.6 0 0 1 21.48 13.50" +
            "L19.15 13.92A7.4 7.4 0 0 1 18.41 15.70L19.77 17.64A9.6 9.6 0 0 1 17.64 19.77L15.70 18.41" +
            "A7.4 7.4 0 0 1 13.92 19.15L13.50 21.48A9.6 9.6 0 0 1 10.50 21.48L10.08 19.15A7.4 7.4 0 0 1 8.30 18.41" +
            "L6.36 19.77A9.6 9.6 0 0 1 4.23 17.64L5.59 15.70A7.4 7.4 0 0 1 4.85 13.92L2.52 13.50" +
            "A9.6 9.6 0 0 1 2.52 10.50L4.85 10.08A7.4 7.4 0 0 1 5.59 8.30L4.23 6.36A9.6 9.6 0 0 1 6.36 4.23" +
            "L8.30 5.59A7.4 7.4 0 0 1 10.08 4.85Z" +
            "M8.9 12a3.1 3.1 0 1 0 6.2 0a3.1 3.1 0 1 0-6.2 0z"
    const val POWER = "M12 3v9M7 6.5a8 8 0 1 0 10 0"
    const val PLUS = "M12 5v14M5 12h14"
    const val REFRESH = "M20 12a8 8 0 1 1-2.4-5.7M20 4v5h-5"
    const val GAUGE = "M4.5 18a9 9 0 1 1 15 0M12 14l4-4M11 14a1 1 0 1 0 2 0a1 1 0 1 0-2 0z"
    const val MORE = "M6 12h.01M12 12h.01M18 12h.01"
    const val CHEVRON_RIGHT = "M9 5l7 7-7 7"
    const val CHEVRON_DOWN = "M5 9l7 7 7-7"
    const val HELP = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z" +
            "M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 .8-1 1.7M12 17h.01"
    const val GLOBE = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0zM3 12h18M12 3c3 3 3 15 0 18-3-3-3-15 0-18"
    const val PHONE = "M10 3h4a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3h-4a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3zM11 17.5h2"
    const val WARNING = "M12 4l9 16H3zM12 10v4M12 17h.01"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val PULSE = "M3 12h4l2.5-6 5 12 2.5-6h4"

    private val cache = HashMap<Pair<String, Float>, ImageVector>()

    fun get(path: String, stroke: Float = 1.8f): ImageVector = cache.getOrPut(path to stroke) {
        ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
}
