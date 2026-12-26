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
    const val SERVER =
        "M6.5 4h11a2.5 2.5 0 0 1 2.5 2.5v2a2.5 2.5 0 0 1 -2.5 2.5h-11a2.5 2.5 0 0 1 -2.5 -2.5v-2a2.5 2.5 0 0 1 2.5 -2.5zM6.5 13h11a2.5 2.5 0 0 1 2.5 2.5v2a2.5 2.5 0 0 1 -2.5 2.5h-11a2.5 2.5 0 0 1 -2.5 -2.5v-2a2.5 2.5 0 0 1 2.5 -2.5zM8 7.5h.01M8 16.5h.01"
    const val GEAR =
        "M10.08 4.85L10.50 2.52A9.6 9.6 0 0 1 13.50 2.52L13.92 4.85A7.4 7.4 0 0 1 15.70 5.59L15.70 5.59L17.64 4.23A9.6 9.6 0 0 1 19.77 6.36L18.41 8.30A7.4 7.4 0 0 1 19.15 10.08L19.15 10.08L21.48 10.50A9.6 9.6 0 0 1 21.48 13.50L19.15 13.92A7.4 7.4 0 0 1 18.41 15.70L18.41 15.70L19.77 17.64A9.6 9.6 0 0 1 17.64 19.77L15.70 18.41A7.4 7.4 0 0 1 13.92 19.15L13.92 19.15L13.50 21.48A9.6 9.6 0 0 1 10.50 21.48L10.08 19.15A7.4 7.4 0 0 1 8.30 18.41L8.30 18.41L6.36 19.77A9.6 9.6 0 0 1 4.23 17.64L5.59 15.70A7.4 7.4 0 0 1 4.85 13.92L4.85 13.92L2.52 13.50A9.6 9.6 0 0 1 2.52 10.50L4.85 10.08A7.4 7.4 0 0 1 5.59 8.30L5.59 8.30L4.23 6.36A9.6 9.6 0 0 1 6.36 4.23L8.30 5.59A7.4 7.4 0 0 1 10.08 4.85ZM8.9 12a3.1 3.1 0 1 0 6.2 0a3.1 3.1 0 1 0 -6.2 0z"
    const val POWER = "M12 3v9M7 6.5a8 8 0 1 0 10 0"
    const val PLUS = "M12 5v14M5 12h14"
    const val REFRESH = "M20 12a8 8 0 1 1-2.4-5.7M20 4v5h-5"
    const val GAUGE = "M4.5 18a9 9 0 1 1 15 0M12 14l4-4M11 14a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z"
    const val MORE = "M6 12h.01M12 12h.01M18 12h.01"
    const val CHEVRON_RIGHT = "M9 5l7 7-7 7"
    const val CHEVRON_DOWN = "M5 9l7 7 7-7"
    const val CHEVRON_LEFT = "M15 5l-7 7 7 7"
    const val SEARCH = "M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0zM20 20l-4.2-4.2"
    const val HELP =
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0zM9.5 9.5a2.5 2.5 0 1 1 3.500 2.3c-.7.3-1 .8-1 1.7M12 17h.01"
    const val GLOBE = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0zM3 12h18M12 3c3 3 3 15 0 18-3-3-3-15 0-18"
    const val PHONE = "M10 3h4a3 3 0 0 1 3 3v12a3 3 0 0 1 -3 3h-4a3 3 0 0 1 -3 -3v-12a3 3 0 0 1 3 -3zM11 17.500h2"
    const val PALETTE =
        "M12 3a9 9 0 1 0 0 18c1.500 0 2-1 1.5-2s0-2.500 1.500-2.500h2.500c2 0 3.500-1.500 3.500-4C21 7 17 3 12 3zM7.5 12h.01M9.5 8h.01M14.500 7.500h.01"
    const val APPS =
        "M6 4h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1 -2 2h-2.5a2 2 0 0 1 -2 -2v-2.5a2 2 0 0 1 2 -2zM15.5 4h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1 -2 2h-2.5a2 2 0 0 1 -2 -2v-2.5a2 2 0 0 1 2 -2zM6 13.5h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1 -2 2h-2.5a2 2 0 0 1 -2 -2v-2.5a2 2 0 0 1 2 -2zM15.5 13.5h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1 -2 2h-2.5a2 2 0 0 1 -2 -2v-2.5a2 2 0 0 1 2 -2z"
    const val ROUTE =
        "M3.5 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM15.5 6a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM8.500 18H15a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h6.500"
    const val LAYERS = "M12 4l9 5-9 5-9-5zM3.500 14l8.500 5 8.500-5"
    const val SHIELD = "M12 3l8 3v6c0 5-3.500 8-8 9-4.500-1-8-4-8-9V6z"
    const val CHIP =
        "M8.5 6h7a2.5 2.5 0 0 1 2.5 2.5v7a2.5 2.5 0 0 1 -2.5 2.5h-7a2.5 2.5 0 0 1 -2.5 -2.5v-7a2.5 2.5 0 0 1 2.5 -2.5zM9 3v3M15 3v3M9 18v3M15 18v3M3 9h3M3 15h3M18 9h3M18 15h3"
    const val DNS = "M4 7h16M4 12h10M4 17h13"
    const val MERGE = "M5 5c0 6 7 4 7 10v4M19 5c0 6-7 4-7 10"
    const val CUT =
        "M3.5 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM3.5 17a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM8 8.500L19 17M8 15.500L19 7"
    const val PULSE = "M3 12h4l2.500-6 5 12 2.500-6h4"
    const val SLIDERS =
        "M4 8h9M19 8h1M4 16h1M11 16h9M13.5 8a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM5.5 16a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z"
    const val SWAP = "M7 4L3.500 8 7 12M3.500 8H17M17 12l3.500 4-3.500 4M20.500 16H7"
    const val FILE = "M7 3h7l5 5v13H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM14 3v5h5"
    const val CLOUD = "M7 18h10a4 4 0 0 0 .5-8 6 6 0 0 0-11.500 1.500A3.300 3.300 0 0 0 7 18z"
    const val TEXT = "M5 6h14M5 10h14M5 14h9M5 18h12"
    const val UP = "M12 20V5M6 11l6-6 6 6"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val WARNING = "M12 4l9 16H3zM12 10v4M12 17h.01"
    const val TRASH = "M5 7h14M10 4h4M7 7l1 13h8l1-13M10 11v5M14 11v5"
    const val CHECK = "M5 12.500l4.500 4.500L19 7.500"
    const val STAR = "M12 4l2.4 5 5.4.7-4 3.8 1 5.4-4.8-2.7-4.8 2.7 1-5.4-4-3.8 5.4-.7z"
    const val FOLD = "M7 4l5 5 5-5M7 20l5-5 5 5"
    const val INFO = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0zM12 11v6M12 7.500h.01"

    const val USER = "M12 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM5 20c0-3.5 3-6 7-6s7 2.5 7 6"
    const val LOCK = "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3"
    const val FOLDER = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
    const val CODE = "M8 7l-5 5 5 5M16 7l5 5-5 5M14 5l-4 14"
    const val EXTERNAL = "M8 16L16 8M9 8h7v7"

    const val SCAN =
        "M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2M7 12h10"
    const val STOP = "M7 7h10v10H7z"
    const val FLASH = "M13 3L5 14h6l-1 7 8-11h-6z"
    const val FLASH_OFF = "M13 3L5 14h6l-1 7 8-11h-6zM4 4l16 16"
    const val IMAGE = "M5 5h14a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM4 16l5-5 4 4 3-3 4 4M15 9h.01"

    /** The paper plane of Telegram: a solid shape, drawn with [getFilled]. */
    const val TELEGRAM = "M21 4L3 10.8l5.2 2.4 1.2 6.4 3-3.8 4.8 3.6z"

    private val cache = HashMap<Pair<String, Float>, ImageVector>()
    private val filledCache = HashMap<String, ImageVector>()

    /** A solid icon: the shape is filled, and its corners are rounded by a thin line of the same color. */
    fun getFilled(path: String): ImageVector = filledCache.getOrPut(path) {
        ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.4f,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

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
