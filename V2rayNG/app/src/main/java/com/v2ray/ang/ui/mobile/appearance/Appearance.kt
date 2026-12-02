package com.v2ray.ang.ui.mobile.appearance

import androidx.compose.ui.graphics.Color

/** The colour themes; [background] is null for the two decided at run time. */
internal enum class ThemeChoice(val value: String, val background: Color?) {
    BLACK("black", Color(0xFF000000)),
    WHITE("white", Color(0xFFF2F2F7)),
    GRAPHITE("graphite", Color(0xFF1C1C1E)),
    MIDNIGHT("midnight", Color(0xFF07101F)),
    FOREST("forest", Color(0xFF07140F)),
    WINE("wine", Color(0xFF18080D)),
    PLUM("plum", Color(0xFF120A1E)),
    OCEAN("ocean", Color(0xFF04171C)),
    SAND("sand", Color(0xFFF1EBE0)),
    LILAC("lilac", Color(0xFFECE8F6)),
    SYSTEM("system", null),
    CUSTOM("custom", null);

    companion object {
        fun fromValue(value: String?): ThemeChoice? = entries.firstOrNull { it.value == value }
    }
}

/** The accent colours; [color] is null for the three decided at run time. */
internal enum class AccentChoice(val value: String, val color: Color?) {
    AUTO("auto", null),
    WALLPAPER("dyn", null),
    BLUE("blue", Color(0xFF0A84FF)),
    CYAN("cyan", Color(0xFF64D2FF)),
    GREEN("green", Color(0xFF30D158)),
    LIME("lime", Color(0xFFC4E456)),
    YELLOW("yellow", Color(0xFFFFD60A)),
    ORANGE("orange", Color(0xFFFF9F0A)),
    RED("red", Color(0xFFFF453A)),
    PINK("pink", Color(0xFFFF6FAE)),
    PURPLE("purple", Color(0xFFBF5AF2)),
    CUSTOM("custom", null);

    companion object {
        fun fromValue(value: String?): AccentChoice? = entries.firstOrNull { it.value == value }
    }
}

/** What is drawn behind the cards. */
internal enum class BackdropStyle(val value: String) {
    LINES("lines"),
    GLOW("glow"),
    PLAIN("plain"),
    PHOTO("photo");

    companion object {
        fun fromValue(value: String?): BackdropStyle = entries.firstOrNull { it.value == value } ?: LINES
    }
}

/** Everything the appearance page changes. */
internal data class Appearance(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val customBackground: Int = DEFAULT_CUSTOM_BACKGROUND,
    val accent: AccentChoice = AccentChoice.AUTO,
    val customAccent: Int = DEFAULT_CUSTOM_ACCENT,
    val backdrop: BackdropStyle = BackdropStyle.LINES,
    val photoVersion: Long = 0L,
    val backdropBlur: Int = 0,
    val glass: Int = DEFAULT_GLASS,
    val radius: Int = DEFAULT_RADIUS,
    val orbSize: Int = DEFAULT_ORB_SIZE,
    val textScale: Float = 1f,
    val monoPing: Boolean = false,
    val compact: Boolean = false,
    val showFlags: Boolean = true,
    val showRoute: Boolean = true,
    val showProvider: Boolean = true,
    val showLabels: Boolean = true,
) {
    companion object {
        const val DEFAULT_CUSTOM_BACKGROUND = 0xFF101418.toInt()
        const val DEFAULT_CUSTOM_ACCENT = 0xFF7AA2FF.toInt()
        const val DEFAULT_GLASS = 8
        const val DEFAULT_RADIUS = 24
        const val DEFAULT_ORB_SIZE = 184
        val BLUR_RANGE = 0..40
        val GLASS_RANGE = 2..24
        val RADIUS_RANGE = 8..34
        val ORB_RANGE = 150..250
        val TEXT_SCALES = listOf(0.9f, 1f, 1.1f)
    }
}

/** The colours an appearance resolves to. */
internal data class AnfimPalette(
    val light: Boolean,
    val background: Color,
    val text: Color,
    val accent: Color,
    val onAccent: Color,
    val card: Color,
    val good: Color,
    val fair: Color,
    val bad: Color,
)

/** Pure functions only, so the colour rules are covered by plain JVM tests. */
internal object AppearanceLogic {
    private val BLACK = Color(0xFF000000)
    private val WHITE = Color(0xFFFFFFFF)
    private val SYSTEM_LIGHT = Color(0xFFF2F2F7)

    /** The theme of an installation that has only the older night mode setting. */
    fun themeFromNightMode(mode: String?): ThemeChoice = when (mode) {
        "1" -> ThemeChoice.WHITE
        "2" -> ThemeChoice.BLACK
        else -> ThemeChoice.SYSTEM
    }

    /** The night mode setting that matches a theme, for the parts of the app that read it. */
    fun nightModeFor(theme: ThemeChoice, light: Boolean): String = when {
        theme == ThemeChoice.SYSTEM -> "0"
        light -> "1"
        else -> "2"
    }

    fun luminance(color: Color): Float = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

    /** [share] of [first] with the rest of [second], mixed channel by channel. */
    fun mix(first: Color, second: Color, share: Float): Color {
        val part = share.coerceIn(0f, 1f)
        return Color(
            red = first.red * part + second.red * (1f - part),
            green = first.green * part + second.green * (1f - part),
            blue = first.blue * part + second.blue * (1f - part),
        )
    }

    private fun baseBackground(appearance: Appearance, systemDark: Boolean): Color {
        val color = when (appearance.theme) {
            ThemeChoice.CUSTOM -> Color(appearance.customBackground)
            ThemeChoice.SYSTEM -> if (systemDark) BLACK else SYSTEM_LIGHT
            else -> appearance.theme.background ?: BLACK
        }
        // A photo is always dimmed and read with white text, so a pale theme gives way under it.
        return if (appearance.backdrop == BackdropStyle.PHOTO && luminance(color) > LIGHT_FROM) BLACK else color
    }

    fun isLight(appearance: Appearance, systemDark: Boolean): Boolean =
        appearance.backdrop != BackdropStyle.PHOTO &&
            luminance(baseBackground(appearance, systemDark)) > LIGHT_FROM

    /** [wallpaper] is the accent the system takes from the wallpaper, when it can. */
    fun palette(appearance: Appearance, systemDark: Boolean, wallpaper: Color?): AnfimPalette {
        val background = baseBackground(appearance, systemDark)
        val light = isLight(appearance, systemDark)
        val text = if (light) BLACK else WHITE
        val chosen = when (appearance.accent) {
            AccentChoice.AUTO -> text
            AccentChoice.WALLPAPER -> wallpaper ?: text
            AccentChoice.CUSTOM -> Color(appearance.customAccent)
            else -> appearance.accent.color ?: text
        }
        // A pale accent on a pale page, or a dark one on a dark page, is shifted until it reads.
        val accent = when {
            light && luminance(chosen) > 0.45f -> mix(chosen, BLACK, 0.52f)
            !light && luminance(chosen) < 0.28f -> mix(chosen, WHITE, 0.55f)
            else -> chosen
        }
        val glass = appearance.glass.coerceIn(Appearance.GLASS_RANGE.first, Appearance.GLASS_RANGE.last)
        val card = when {
            appearance.backdrop == BackdropStyle.PHOTO ->
                mix(WHITE, BLACK, glass / 100f).copy(alpha = 0.62f)
            light -> mix(WHITE, background, minOf(94f, 40f + glass * 3.5f) / 100f)
            else -> mix(WHITE, background, glass * 0.75f / 100f).copy(alpha = 0.94f)
        }
        return AnfimPalette(
            light = light,
            background = background,
            text = text,
            accent = accent,
            onAccent = if (luminance(accent) > 0.6f) BLACK else WHITE,
            card = card,
            good = if (light) Color(0xFF1F9D45) else Color(0xFF30D158),
            fair = if (light) Color(0xFFB27700) else Color(0xFFFFD60A),
            bad = if (light) Color(0xFFD62F26) else Color(0xFFFF5A50),
        )
    }

    /** Hue in degrees, saturation and brightness from 0 to 1. */
    fun toHsv(argb: Int): Triple<Float, Float, Float> {
        val red = (argb shr 16 and 0xFF) / 255f
        val green = (argb shr 8 and 0xFF) / 255f
        val blue = (argb and 0xFF) / 255f
        val top = maxOf(red, green, blue)
        val range = top - minOf(red, green, blue)
        val hue = when {
            range == 0f -> 0f
            top == red -> 60f * ((green - blue) / range)
            top == green -> 60f * ((blue - red) / range + 2f)
            else -> 60f * ((red - green) / range + 4f)
        }
        return Triple((hue + 360f) % 360f, if (top == 0f) 0f else range / top, top)
    }

    fun fromHsv(hue: Float, saturation: Float, value: Float): Int {
        fun channel(offset: Float): Int {
            val position = (offset + hue / 60f) % 6f
            val level = value - value * saturation * maxOf(0f, minOf(position, 4f - position, 1f))
            return (level * 255f + 0.5f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(5f) shl 16) or (channel(3f) shl 8) or channel(1f)
    }

    private const val LIGHT_FROM = 0.55f
}
