package com.v2ray.ang.ui.mobile.appearance

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.settings.ChoiceSheet
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.Segmented
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SliderBlock
import com.v2ray.ang.ui.mobile.settings.StoredSwitch
import com.v2ray.ang.ui.mobile.settings.Swatch
import com.v2ray.ang.ui.mobile.settings.SwatchGrid
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.rainbow
import com.v2ray.ang.ui.mobile.settings.solid
import com.v2ray.ang.ui.mobile.settings.split
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class AppearanceSheet { CUSTOM_BACKGROUND, CUSTOM_ACCENT, LANGUAGE }

@Composable
internal fun themeLabel(theme: ThemeChoice): String = stringResource(
    when (theme) {
        ThemeChoice.BLACK -> R.string.anfim_theme_black
        ThemeChoice.WHITE -> R.string.anfim_theme_white
        ThemeChoice.GRAPHITE -> R.string.anfim_theme_graphite
        ThemeChoice.MIDNIGHT -> R.string.anfim_theme_midnight
        ThemeChoice.FOREST -> R.string.anfim_theme_forest
        ThemeChoice.WINE -> R.string.anfim_theme_wine
        ThemeChoice.PLUM -> R.string.anfim_theme_plum
        ThemeChoice.OCEAN -> R.string.anfim_theme_ocean
        ThemeChoice.SAND -> R.string.anfim_theme_sand
        ThemeChoice.LILAC -> R.string.anfim_theme_lilac
        ThemeChoice.SYSTEM -> R.string.anfim_theme_system
        ThemeChoice.CUSTOM -> R.string.anfim_color_custom
    }
)

@Composable
internal fun accentLabel(accent: AccentChoice): String = stringResource(
    when (accent) {
        AccentChoice.AUTO -> R.string.anfim_accent_auto
        AccentChoice.WALLPAPER -> R.string.anfim_accent_wallpaper
        AccentChoice.BLUE -> R.string.anfim_accent_blue
        AccentChoice.CYAN -> R.string.anfim_accent_cyan
        AccentChoice.GREEN -> R.string.anfim_accent_green
        AccentChoice.LIME -> R.string.anfim_accent_lime
        AccentChoice.YELLOW -> R.string.anfim_accent_yellow
        AccentChoice.ORANGE -> R.string.anfim_accent_orange
        AccentChoice.RED -> R.string.anfim_accent_red
        AccentChoice.PINK -> R.string.anfim_accent_pink
        AccentChoice.PURPLE -> R.string.anfim_accent_purple
        AccentChoice.CUSTOM -> R.string.anfim_color_custom
    }
)

/** Whether this device can take an accent colour from the wallpaper. */
private val wallpaperAccentSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The appearance page: themes, accents, background, button, text size, lists and the home screen. */
@Composable
internal fun AppearancePage(
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onUiSettingsChanged: () -> Unit,
) {
    val appearance by AppearanceStore.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by rememberSaveable { mutableStateOf<AppearanceSheet?>(null) }

    val photoFailed = stringResource(R.string.anfim_photo_failed)
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) { BackdropPhoto.save(context, uri) }
            if (saved) {
                AppearanceStore.update { it.copy(backdrop = BackdropStyle.PHOTO, photoVersion = System.currentTimeMillis()) }
            } else {
                Toast.makeText(context, photoFailed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SettingsPage(
        title = stringResource(R.string.anfim_appearance),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBack,
        bottomPadding = bottomPadding,
    ) {
        SectionHeader(stringResource(R.string.anfim_theme))
        SwatchGrid(
            ThemeChoice.entries.map { theme ->
                val brush = when (theme) {
                    ThemeChoice.SYSTEM -> split(Color.Black, Color(0xFFF2F2F7))
                    ThemeChoice.CUSTOM ->
                        if (appearance.theme == theme) solid(Color(appearance.customBackground)) else rainbow()
                    else -> solid(theme.background ?: Color.Black)
                }
                Swatch(themeLabel(theme), brush, appearance.theme == theme) {
                    AppearanceStore.update { it.copy(theme = theme) }
                    if (theme == ThemeChoice.CUSTOM) sheet = AppearanceSheet.CUSTOM_BACKGROUND
                }
            }
        )

        SectionHeader(stringResource(R.string.anfim_accent))
        SwatchGrid(
            AccentChoice.entries.filter { it != AccentChoice.WALLPAPER || wallpaperAccentSupported }.map { accent ->
                val brush = when (accent) {
                    AccentChoice.AUTO -> split(Color.White, Color.Black)
                    AccentChoice.WALLPAPER -> solid(Color(0xFFA8C7FA))
                    AccentChoice.CUSTOM ->
                        if (appearance.accent == accent) solid(Color(appearance.customAccent)) else rainbow()
                    else -> solid(accent.color ?: Color.White)
                }
                Swatch(accentLabel(accent), brush, appearance.accent == accent) {
                    AppearanceStore.update { it.copy(accent = accent) }
                    if (accent == AccentChoice.CUSTOM) sheet = AppearanceSheet.CUSTOM_ACCENT
                }
            }
        )

        SectionHeader(stringResource(R.string.anfim_backdrop))
        val photoChosen = appearance.photoVersion > 0L
        SettingsGroup(
            buildList<@Composable () -> Unit> {
                add {
                    Segmented(
                        options = listOf(
                            BackdropStyle.LINES to stringResource(R.string.anfim_backdrop_lines),
                            BackdropStyle.GLOW to stringResource(R.string.anfim_backdrop_glow),
                            BackdropStyle.PLAIN to stringResource(R.string.anfim_backdrop_plain),
                            BackdropStyle.PHOTO to stringResource(R.string.anfim_backdrop_photo),
                        ),
                        selected = appearance.backdrop,
                        onSelect = { style ->
                            if (style == BackdropStyle.PHOTO && !photoChosen) pickPhoto.launch("image/*")
                            else AppearanceStore.update { it.copy(backdrop = style) }
                        },
                    )
                }
                if (appearance.backdrop == BackdropStyle.PHOTO) {
                    add {
                        SettingsRow(
                            title = stringResource(R.string.anfim_pick_photo),
                            onClick = { pickPhoto.launch("image/*") },
                            iconPath = AnfimIcons.FILE,
                        )
                    }
                    add {
                        SliderBlock(
                            label = stringResource(R.string.anfim_photo_blur),
                            valueText = appearance.backdropBlur.toString(),
                            value = appearance.backdropBlur.toFloat(),
                            range = Appearance.BLUR_RANGE.first.toFloat()..Appearance.BLUR_RANGE.last.toFloat(),
                            onChange = { v -> AppearanceStore.preview { it.copy(backdropBlur = v.roundToInt()) } },
                            onFinished = AppearanceStore::commit,
                        )
                    }
                }
                add {
                    SliderBlock(
                        label = stringResource(R.string.anfim_glass),
                        valueText = "${appearance.glass}%",
                        value = appearance.glass.toFloat(),
                        range = Appearance.GLASS_RANGE.first.toFloat()..Appearance.GLASS_RANGE.last.toFloat(),
                        onChange = { v -> AppearanceStore.preview { it.copy(glass = v.roundToInt()) } },
                        onFinished = AppearanceStore::commit,
                    )
                }
                add {
                    SliderBlock(
                        label = stringResource(R.string.anfim_radius),
                        valueText = appearance.radius.toString(),
                        value = appearance.radius.toFloat(),
                        range = Appearance.RADIUS_RANGE.first.toFloat()..Appearance.RADIUS_RANGE.last.toFloat(),
                        onChange = { v -> AppearanceStore.preview { it.copy(radius = v.roundToInt()) } },
                        onFinished = AppearanceStore::commit,
                    )
                }
            }
        )

        SectionHeader(stringResource(R.string.anfim_connect_button))
        SettingsGroup({
            SliderBlock(
                label = stringResource(R.string.anfim_size),
                valueText = appearance.orbSize.toString(),
                value = appearance.orbSize.toFloat(),
                range = Appearance.ORB_RANGE.first.toFloat()..Appearance.ORB_RANGE.last.toFloat(),
                onChange = { v -> AppearanceStore.preview { it.copy(orbSize = v.roundToInt()) } },
                onFinished = AppearanceStore::commit,
            )
        })

        SectionHeader(stringResource(R.string.anfim_text_size))
        SettingsGroup({
            Segmented(
                options = listOf(
                    Appearance.TEXT_SCALES[0] to stringResource(R.string.anfim_text_small),
                    Appearance.TEXT_SCALES[1] to stringResource(R.string.anfim_text_normal),
                    Appearance.TEXT_SCALES[2] to stringResource(R.string.anfim_text_large),
                ),
                selected = appearance.textScale,
                onSelect = { scale -> AppearanceStore.update { it.copy(textScale = scale) } },
            )
        })

        SectionHeader(stringResource(R.string.anfim_server_list))
        SettingsGroup(
            {
                SwitchRow(stringResource(R.string.anfim_compact), appearance.compact, { on ->
                    AppearanceStore.update { it.copy(compact = on) }
                })
            },
            {
                SwitchRow(stringResource(R.string.anfim_mono_ping), appearance.monoPing, { on ->
                    AppearanceStore.update { it.copy(monoPing = on) }
                })
            },
            {
                SwitchRow(stringResource(R.string.anfim_flags), appearance.showFlags, { on ->
                    AppearanceStore.update { it.copy(showFlags = on) }
                })
            },
            { StoredSwitch(R.string.title_pref_double_column_display, AppConfig.PREF_DOUBLE_COLUMN_DISPLAY, false, onChanged = onUiSettingsChanged) },
            { StoredSwitch(R.string.title_pref_group_all_display, AppConfig.PREF_GROUP_ALL_DISPLAY, false, onChanged = onUiSettingsChanged) },
            { StoredSwitch(R.string.title_pref_confirm_remove, AppConfig.PREF_CONFIRM_REMOVE, false, onChanged = onUiSettingsChanged) },
        )

        SectionHeader(stringResource(R.string.anfim_home_screen))
        SettingsGroup(
            {
                SwitchRow(stringResource(R.string.anfim_show_route), appearance.showRoute, { on ->
                    AppearanceStore.update { it.copy(showRoute = on) }
                })
            },
            {
                SwitchRow(stringResource(R.string.anfim_show_provider), appearance.showProvider, { on ->
                    AppearanceStore.update { it.copy(showProvider = on) }
                })
            },
            { StoredSwitch(R.string.title_pref_speed_enabled, AppConfig.PREF_SPEED_ENABLED, false, onChanged = onUiSettingsChanged) },
            {
                SwitchRow(stringResource(R.string.anfim_tab_labels), appearance.showLabels, { on ->
                    AppearanceStore.update { it.copy(showLabels = on) }
                })
            },
        )

        val languageNames = stringArrayResource(R.array.language_select).toList()
        val languageCodes = stringArrayResource(R.array.language_select_value).toList()
        var language by remember {
            mutableStateOf(MmkvManager.decodeSettingsString(AppConfig.PREF_LANGUAGE, "auto") ?: "auto")
        }
        SectionHeader(stringResource(R.string.title_language))
        SettingsGroup({
            SettingsRow(
                title = stringResource(R.string.title_language),
                onClick = { sheet = AppearanceSheet.LANGUAGE },
                iconPath = AnfimIcons.GLOBE,
                value = languageNames.getOrNull(languageCodes.indexOf(language)),
            )
        })
        if (sheet == AppearanceSheet.LANGUAGE) {
            ChoiceSheet(
                title = stringResource(R.string.title_language),
                options = languageCodes.zip(languageNames),
                selected = language,
                onPick = { code ->
                    language = code
                    AppLocaleManager.setApplicationLanguage(code)
                },
                onDismiss = { sheet = null },
            )
        }

        SectionHeader("")
        SettingsGroup({
            SettingsRow(
                title = stringResource(R.string.anfim_reset_look),
                onClick = { AppearanceStore.reset() },
                iconPath = AnfimIcons.REFRESH,
                chevron = false,
            )
        })
    }

    when (sheet) {
        AppearanceSheet.CUSTOM_BACKGROUND -> ColorSheet(
            title = stringResource(R.string.anfim_custom_background),
            initial = appearance.customBackground,
            onChange = { color -> AppearanceStore.preview { it.copy(theme = ThemeChoice.CUSTOM, customBackground = color) } },
            onDismiss = {
                AppearanceStore.commit()
                sheet = null
            },
        )

        AppearanceSheet.CUSTOM_ACCENT -> ColorSheet(
            title = stringResource(R.string.anfim_custom_accent),
            initial = appearance.customAccent,
            onChange = { color -> AppearanceStore.preview { it.copy(accent = AccentChoice.CUSTOM, customAccent = color) } },
            onDismiss = {
                AppearanceStore.commit()
                sheet = null
            },
        )

        else -> Unit
    }
}

/** Hue, saturation and brightness sliders; the page behind shows every change at once. */
@Composable
private fun ColorSheet(title: String, initial: Int, onChange: (Int) -> Unit, onDismiss: () -> Unit) {
    AnfimSheet(title = title, onDismiss = onDismiss) { close ->
        val start = remember { AppearanceLogic.toHsv(initial) }
        var hue by remember { mutableFloatStateOf(start.first) }
        var saturation by remember { mutableFloatStateOf(start.second) }
        var brightness by remember { mutableFloatStateOf(start.third) }
        val current = AppearanceLogic.fromHsv(hue, saturation, brightness)
        fun push(newHue: Float = hue, newSaturation: Float = saturation, newBrightness: Float = brightness) {
            hue = newHue
            saturation = newSaturation
            brightness = newBrightness
            onChange(AppearanceLogic.fromHsv(newHue, newSaturation, newBrightness))
        }
        Column(Modifier.padding(bottom = 6.dp)) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(innerShape())
                    .background(Color(current))
                    .border(androidx.compose.foundation.BorderStroke(1.dp, lineColor()), innerShape())
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            SettingsGroup(
                {
                    SliderBlock(
                        label = stringResource(R.string.anfim_hue),
                        valueText = "${hue.roundToInt()}°",
                        value = hue,
                        range = 0f..360f,
                        onChange = { push(newHue = it) },
                        onFinished = {},
                    )
                },
                {
                    SliderBlock(
                        label = stringResource(R.string.anfim_saturation),
                        valueText = "${(saturation * 100).roundToInt()}%",
                        value = saturation,
                        range = 0f..1f,
                        onChange = { push(newSaturation = it) },
                        onFinished = {},
                    )
                },
                {
                    SliderBlock(
                        label = stringResource(R.string.anfim_brightness),
                        valueText = "${(brightness * 100).roundToInt()}%",
                        value = brightness,
                        range = 0f..1f,
                        onChange = { push(newBrightness = it) },
                        onFinished = {},
                    )
                },
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
            SheetButton(stringResource(R.string.anfim_welcome_done), filled = true, modifier = Modifier.fillMaxWidth()) {
                close {}
            }
        }
    }
}
