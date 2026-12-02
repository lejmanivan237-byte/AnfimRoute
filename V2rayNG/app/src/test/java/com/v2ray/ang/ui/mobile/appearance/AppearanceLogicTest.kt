package com.v2ray.ang.ui.mobile.appearance

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppearanceLogicTest {
    @Test
    fun `an installation with only the night mode setting keeps its look`() {
        assertEquals(ThemeChoice.SYSTEM, AppearanceLogic.themeFromNightMode(null))
        assertEquals(ThemeChoice.SYSTEM, AppearanceLogic.themeFromNightMode("0"))
        assertEquals(ThemeChoice.WHITE, AppearanceLogic.themeFromNightMode("1"))
        assertEquals(ThemeChoice.BLACK, AppearanceLogic.themeFromNightMode("2"))
    }

    @Test
    fun `the older night mode setting follows the chosen theme`() {
        assertEquals("0", AppearanceLogic.nightModeFor(ThemeChoice.SYSTEM, light = false))
        assertEquals("1", AppearanceLogic.nightModeFor(ThemeChoice.SAND, light = true))
        assertEquals("2", AppearanceLogic.nightModeFor(ThemeChoice.OCEAN, light = false))
    }

    @Test
    fun `pale themes read as light and dark ones as dark`() {
        fun light(theme: ThemeChoice) = AppearanceLogic.isLight(Appearance(theme = theme), systemDark = true)
        assertTrue(light(ThemeChoice.WHITE))
        assertTrue(light(ThemeChoice.SAND))
        assertTrue(light(ThemeChoice.LILAC))
        assertFalse(light(ThemeChoice.BLACK))
        assertFalse(light(ThemeChoice.GRAPHITE))
        assertFalse(light(ThemeChoice.MIDNIGHT))
    }

    @Test
    fun `the system theme follows the phone`() {
        val system = Appearance(theme = ThemeChoice.SYSTEM)
        assertTrue(AppearanceLogic.isLight(system, systemDark = false))
        assertFalse(AppearanceLogic.isLight(system, systemDark = true))
    }

    @Test
    fun `a custom background is light or dark by its own brightness`() {
        val pale = Appearance(theme = ThemeChoice.CUSTOM, customBackground = 0xFFF5F0E0.toInt())
        val deep = Appearance(theme = ThemeChoice.CUSTOM, customBackground = 0xFF101418.toInt())
        assertTrue(AppearanceLogic.isLight(pale, systemDark = true))
        assertFalse(AppearanceLogic.isLight(deep, systemDark = false))
    }

    @Test
    fun `a photo is always read with light text`() {
        val photo = Appearance(theme = ThemeChoice.WHITE, backdrop = BackdropStyle.PHOTO)
        val palette = AppearanceLogic.palette(photo, systemDark = false, wallpaper = null)
        assertFalse(palette.light)
        assertEquals(Color.White, palette.text)
    }

    @Test
    fun `the black and white accent follows the text colour`() {
        val dark = AppearanceLogic.palette(Appearance(theme = ThemeChoice.BLACK, accent = AccentChoice.AUTO), true, null)
        val light = AppearanceLogic.palette(Appearance(theme = ThemeChoice.WHITE, accent = AccentChoice.AUTO), false, null)
        assertEquals(Color.White, dark.accent)
        assertEquals(Color.Black, dark.onAccent)
        assertEquals(Color.Black, light.accent)
        assertEquals(Color.White, light.onAccent)
    }

    @Test
    fun `an accent that would vanish on the page is shifted until it reads`() {
        val yellowOnWhite = AppearanceLogic.palette(Appearance(theme = ThemeChoice.WHITE, accent = AccentChoice.YELLOW), false, null)
        assertTrue(AppearanceLogic.luminance(yellowOnWhite.accent) < AppearanceLogic.luminance(Color(0xFFFFD60A)))
        val customDarkOnBlack = AppearanceLogic.palette(
            Appearance(theme = ThemeChoice.BLACK, accent = AccentChoice.CUSTOM, customAccent = 0xFF101040.toInt()),
            true,
            null,
        )
        assertTrue(AppearanceLogic.luminance(customDarkOnBlack.accent) > AppearanceLogic.luminance(Color(0xFF101040)))
    }

    @Test
    fun `the wallpaper accent falls back to black and white without a wallpaper colour`() {
        val appearance = Appearance(theme = ThemeChoice.BLACK, accent = AccentChoice.WALLPAPER)
        assertEquals(Color.White, AppearanceLogic.palette(appearance, true, null).accent)
        val blue = Color(0xFF0A84FF)
        assertEquals(blue, AppearanceLogic.palette(appearance, true, blue).accent)
    }

    @Test
    fun `a denser card is lighter on a dark page`() {
        val thin = AppearanceLogic.palette(Appearance(theme = ThemeChoice.BLACK, glass = 2), true, null).card
        val thick = AppearanceLogic.palette(Appearance(theme = ThemeChoice.BLACK, glass = 24), true, null).card
        assertTrue(thick.red > thin.red)
    }

    @Test
    fun `hue saturation and brightness convert both ways`() {
        for (argb in listOf(0xFF0A84FF.toInt(), 0xFFFF453A.toInt(), 0xFF30D158.toInt(), 0xFF7F7F7F.toInt(), 0xFF000000.toInt())) {
            val (hue, saturation, value) = AppearanceLogic.toHsv(argb)
            val back = AppearanceLogic.fromHsv(hue, saturation, value)
            for (shift in listOf(16, 8, 0)) {
                val expected = argb shr shift and 0xFF
                val actual = back shr shift and 0xFF
                assertTrue(kotlin.math.abs(expected - actual) <= 1, "channel at $shift: $expected vs $actual")
            }
        }
    }

    @Test
    fun `an unknown stored value falls back`() {
        assertEquals(BackdropStyle.LINES, BackdropStyle.fromValue(null))
        assertEquals(BackdropStyle.LINES, BackdropStyle.fromValue("video"))
        assertEquals(BackdropStyle.PHOTO, BackdropStyle.fromValue("photo"))
        assertEquals(null, ThemeChoice.fromValue("neon"))
        assertEquals(ThemeChoice.PLUM, ThemeChoice.fromValue("plum"))
        assertEquals(null, AccentChoice.fromValue("neon"))
    }
}
