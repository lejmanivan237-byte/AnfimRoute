package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import com.v2ray.ang.ui.mobile.appearance.AccentChoice
import com.v2ray.ang.ui.mobile.appearance.AnfimPalette
import com.v2ray.ang.ui.mobile.appearance.Appearance
import com.v2ray.ang.ui.mobile.appearance.AppearanceLogic
import com.v2ray.ang.ui.mobile.appearance.AppearanceStore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Black and white by default; wallpaper colours are a separate opt-in.
private val LightColor = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E3E9),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E3E9),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF1F9D45),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDEFD6),
    onTertiaryContainer = Color(0xFF0B3D1B),
    error = Color(0xFFD62F26),
    errorContainer = Color(0xFFFFDAD6),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF2F2F7),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE3E3E9),
    onSurfaceVariant = Color(0xFF5F5F66),
    outline = Color(0xFF8A8A92),
    outlineVariant = Color(0xFFD5D5DC),
    inverseSurface = Color(0xFF1C1C1E),
    inverseOnSurface = Color(0xFFF2F2F7),
    inversePrimary = Color(0xFFFFFFFF),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDEDF2),
    surfaceContainerHighest = Color(0xFFE3E3E9),
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2C2C2E),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFF30D158),
    onTertiary = Color(0xFF00210B),
    tertiaryContainer = Color(0xFF11401F),
    onTertiaryContainer = Color(0xFFB9F5C8),
    error = Color(0xFFFF5A50),
    errorContainer = Color(0xFF5C1A16),
    onError = Color(0xFF000000),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF6B6B70),
    outlineVariant = Color(0xFF2C2C2E),
    inverseSurface = Color(0xFFF2F2F7),
    inverseOnSurface = Color(0xFF1C1C1E),
    inversePrimary = Color(0xFF000000),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0E10),
    surfaceContainer = Color(0xFF141416),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF2C2C2E),
)

// Semantic Colors
val colorPing = Color(0xFF009966) // Green
val colorPingRed = Color(0xFFFF0099) // Pink Red
val colorConfigType = Color(0xFFf97910) // Orange
val colorFabActive = Color(0xFFf97910) // Orange
val dividerColorLight = Color(0xFFE0E0E0) // Light Gray
val dividerColorDark = Color(0xFF424242) // Dark Gray

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    /** The two older settings are kept; the appearance of the app follows them when they change. */
    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
        AppearanceStore.update { it.copy(theme = AppearanceLogic.themeFromNightMode(mode)) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
        AppearanceStore.update {
            it.copy(accent = if (enabled) AccentChoice.WALLPAPER else AccentChoice.AUTO)
        }
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
        AppearanceStore.refresh()
    }
}

/** The colours and the look chosen on the appearance page, for every screen below [AppTheme]. */
internal val LocalAppearance = compositionLocalOf { Appearance() }
internal val LocalAnfimPalette = compositionLocalOf { AppearanceLogic.palette(Appearance(), true, null) }

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val appearance by AppearanceStore.state.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    // The colour the system takes from the wallpaper; only Android 12 and newer has one.
    val wallpaper = if (appearance.accent == AccentChoice.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context).primary
    } else null
    val palette = remember(appearance, systemDark, wallpaper) {
        AppearanceLogic.palette(appearance, systemDark, wallpaper)
    }
    val colorScheme = remember(palette) { schemeOf(palette) }
    val dark = !palette.light
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = palette.light
                isAppearanceLightNavigationBars = palette.light
            }
        }
    }
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDarkTheme provides dark,
        LocalAppearance provides appearance,
        LocalAnfimPalette provides palette,
        LocalDensity provides Density(density.density, density.fontScale * appearance.textScale),
        LocalAppNotification provides AppNotificationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppNotificationBridge()
                content()
            }
        }
    }
}

/** The Material scheme of a palette: its own colours, with the rest derived from text and page. */
private fun schemeOf(palette: AnfimPalette): androidx.compose.material3.ColorScheme {
    val base = if (palette.light) LightColor else DarkColor
    val page = palette.background.copy(alpha = 1f)
    fun tone(share: Float) = AppearanceLogic.mix(palette.text, page, share)
    return base.copy(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = tone(0.12f),
        onPrimaryContainer = palette.text,
        secondary = palette.accent,
        onSecondary = palette.onAccent,
        secondaryContainer = tone(0.12f),
        onSecondaryContainer = palette.text,
        tertiary = palette.good,
        error = palette.bad,
        background = page,
        onBackground = palette.text,
        surface = page,
        onSurface = palette.text,
        surfaceVariant = tone(0.12f),
        onSurfaceVariant = tone(0.62f),
        outline = tone(0.4f),
        outlineVariant = tone(0.15f),
        inverseSurface = palette.text,
        inverseOnSurface = page,
        surfaceTint = palette.accent,
        surfaceContainerLowest = page,
        surfaceContainerLow = tone(0.03f),
        surfaceContainer = tone(0.05f),
        surfaceContainerHigh = tone(0.08f),
        surfaceContainerHighest = tone(0.12f),
    )
}
