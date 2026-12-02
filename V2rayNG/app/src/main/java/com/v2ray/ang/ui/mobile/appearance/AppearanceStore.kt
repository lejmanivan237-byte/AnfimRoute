package com.v2ray.ang.ui.mobile.appearance

import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps the appearance in the settings storage and tells every open screen when it changes. */
internal object AppearanceStore {
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Appearance> = _state.asStateFlow()

    fun refresh() {
        _state.value = read()
    }

    /** Shows a change at once while a slider is dragged; [commit] saves where it stopped. */
    fun preview(change: (Appearance) -> Appearance) {
        _state.value = change(_state.value)
    }

    fun commit() = write(_state.value)

    fun update(change: (Appearance) -> Appearance) {
        val next = change(_state.value)
        write(next)
        _state.value = next
    }

    /** Back to the standard look; the chosen photo file stays for a later return to it. */
    fun reset() = update { Appearance(photoVersion = it.photoVersion) }

    private fun read(): Appearance {
        val defaults = Appearance()
        val accent = AccentChoice.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_ANFIM_ACCENT))
            ?: if (MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)) AccentChoice.WALLPAPER
            else AccentChoice.AUTO
        return Appearance(
            theme = ThemeChoice.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_ANFIM_THEME))
                ?: AppearanceLogic.themeFromNightMode(MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT)),
            customBackground = MmkvManager.decodeSettingsInt(
                AppConfig.PREF_ANFIM_CUSTOM_BACKGROUND,
                defaults.customBackground,
            ),
            accent = accent,
            customAccent = MmkvManager.decodeSettingsInt(AppConfig.PREF_ANFIM_CUSTOM_ACCENT, defaults.customAccent),
            backdrop = BackdropStyle.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_ANFIM_BACKDROP)),
            photoVersion = MmkvManager.decodeSettingsLong(AppConfig.PREF_ANFIM_PHOTO_VERSION, 0L),
            backdropBlur = MmkvManager.decodeSettingsInt(AppConfig.PREF_ANFIM_BLUR, defaults.backdropBlur),
            glass = MmkvManager.decodeSettingsInt(AppConfig.PREF_ANFIM_GLASS, defaults.glass),
            radius = MmkvManager.decodeSettingsInt(AppConfig.PREF_ANFIM_RADIUS, defaults.radius),
            orbSize = MmkvManager.decodeSettingsInt(AppConfig.PREF_ANFIM_ORB_SIZE, defaults.orbSize),
            textScale = MmkvManager.decodeSettingsFloat(AppConfig.PREF_ANFIM_TEXT_SCALE, defaults.textScale),
            monoPing = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_MONO_PING, defaults.monoPing),
            compact = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_COMPACT, defaults.compact),
            showFlags = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_FLAGS, defaults.showFlags),
            showRoute = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_ROUTE, defaults.showRoute),
            showProvider = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_PROVIDER, defaults.showProvider),
            showLabels = MmkvManager.decodeSettingsBool(AppConfig.PREF_ANFIM_LABELS, defaults.showLabels),
        )
    }

    private fun write(value: Appearance) {
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_THEME, value.theme.value)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_CUSTOM_BACKGROUND, value.customBackground)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_ACCENT, value.accent.value)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_CUSTOM_ACCENT, value.customAccent)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_BACKDROP, value.backdrop.value)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_PHOTO_VERSION, value.photoVersion)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_BLUR, value.backdropBlur)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_GLASS, value.glass)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_RADIUS, value.radius)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_ORB_SIZE, value.orbSize)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_TEXT_SCALE, value.textScale)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_MONO_PING, value.monoPing)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_COMPACT, value.compact)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_FLAGS, value.showFlags)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_ROUTE, value.showRoute)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_PROVIDER, value.showProvider)
        MmkvManager.encodeSettings(AppConfig.PREF_ANFIM_LABELS, value.showLabels)
        // The older two settings stay in step: backups and the rest of the app still read them.
        MmkvManager.encodeSettings(
            AppConfig.PREF_UI_MODE_NIGHT,
            AppearanceLogic.nightModeFor(value.theme, AppearanceLogic.isLight(value, systemDark = true)),
        )
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, value.accent == AccentChoice.WALLPAPER)
    }
}
