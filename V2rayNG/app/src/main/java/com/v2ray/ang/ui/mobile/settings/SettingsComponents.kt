package com.v2ray.ang.ui.mobile.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import com.v2ray.ang.R
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.wellColor

/** A scrolling page of the settings tab; [backLabel] is null on the first page. */
@Composable
internal fun SettingsPage(
    title: String,
    backLabel: String?,
    onBack: () -> Unit,
    bottomPadding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            ) {
                if (backLabel != null) BackLink(backLabel, onBack)
                Text(
                    text = title,
                    style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = if (backLabel == null) 14.dp else 0.dp, start = 4.dp, bottom = 6.dp),
                )
                content()
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
internal fun BackLink(label: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onBack)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AnfimIcons.get(AnfimIcons.CHEVRON_LEFT, 2.2f),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .mirrored()
                .size(20.dp),
        )
        Text(
            text = label,
            style = TextStyle(fontSize = 14.7.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Arrows point the other way in right-to-left languages. */
@Composable
internal fun Modifier.mirrored(): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return graphicsLayer { scaleX = if (rtl) -1f else 1f }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 13.4.sp, fontWeight = FontWeight.SemiBold),
        color = subColor(),
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
internal fun Footnote(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
        color = subColor(),
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
    )
}

/** A rounded card whose rows are separated by thin lines; [inset] is where the lines start. */
@Composable
internal fun SettingsGroup(vararg rows: @Composable () -> Unit, inset: Dp = 14.dp) =
    SettingsGroup(rows.toList(), inset)

@Composable
internal fun SettingsGroup(rows: List<@Composable () -> Unit>, inset: Dp = 14.dp) {
    Column(
        Modifier
            .fillMaxWidth()
            .anfimCard()
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                Box(
                    Modifier
                        .padding(start = inset)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(lineColor())
                )
            }
            row()
        }
    }
}

@Composable
internal fun IconTile(
    iconPath: String,
    danger: Boolean = false,
    brand: Color? = null,
    filled: Boolean = false,
) {
    val tone = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(if (brand != null) CircleShape else RoundedCornerShape(11.dp))
            .background(brand ?: tone.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (filled) AnfimIcons.getFilled(iconPath) else AnfimIcons.get(iconPath),
            contentDescription = null,
            tint = if (brand != null) Color.White else tone,
            modifier = Modifier.size(if (filled) 19.dp else 18.dp),
        )
    }
}

@Composable
private fun RowTexts(title: String, subtitle: String?, danger: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            text = title,
            style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp),
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = TextStyle(fontSize = 12.6.sp, lineHeight = 17.sp),
                color = subColor(),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** One tappable row: icon, title, optional note and current value, and a chevron. */
@Composable
internal fun SettingsRow(
    title: String,
    onClick: (() -> Unit)?,
    iconPath: String? = null,
    subtitle: String? = null,
    value: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    chevron: Boolean = onClick != null,
    iconBrand: Color? = null,
    iconFilled: Boolean = false,
    trailingPath: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.38f)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconPath != null) {
            IconTile(iconPath, danger, iconBrand, iconFilled)
            Spacer(Modifier.width(12.dp))
        }
        RowTexts(title, subtitle, danger, Modifier.weight(1f))
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = TextStyle(fontSize = 14.sp),
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
        }
        if (trailingPath != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                AnfimIcons.get(trailingPath),
                contentDescription = null,
                tint = subColor(),
                modifier = Modifier.size(19.dp),
            )
        } else if (chevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_RIGHT),
                contentDescription = null,
                tint = faintColor(),
                modifier = Modifier
                    .mirrored()
                    .size(15.dp),
            )
        }
    }
}

/** A row with a switch. */
@Composable
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    iconPath: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .alpha(if (enabled) 1f else 0.38f)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconPath != null) {
            IconTile(iconPath)
            Spacer(Modifier.width(12.dp))
        }
        RowTexts(title, subtitle, false, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        AnfimSwitch(checked)
    }
}

@Composable
internal fun AnfimSwitch(checked: Boolean) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
        label = "switch",
    )
    val shown = progress.coerceIn(0f, 1f)
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(width = 50.dp, height = 30.dp)
            .clip(CircleShape)
            .background(lerp(ink.copy(alpha = 0.17f), accent, shown))
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (3f + 20f * progress).dp)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .background(lerp(Color.White, MaterialTheme.colorScheme.onPrimary, shown), CircleShape)
        )
    }
}

/** A row of options inside a card; the chosen one is filled with the accent colour. */
@Composable
internal fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(wellColor())
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            val chosen = value == selected
            val fill by animateColorAsState(
                if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                label = "segment",
            )
            val ink by animateColorAsState(
                if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                label = "segment-ink",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(fill)
                    .selectable(selected = chosen, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = TextStyle(fontSize = 13.1.sp, fontWeight = FontWeight.SemiBold),
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A labelled slider; [onChange] runs while dragging and [onFinished] once the finger is up. */
@Composable
internal fun SliderBlock(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = TextStyle(fontSize = 16.sp), color = MaterialTheme.colorScheme.onSurface)
            Text(valueText, style = TextStyle(fontSize = 14.4.sp, fontFeatureSettings = "tnum"), color = subColor())
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
            ),
        )
    }
}

/** One colour of a swatch grid. */
internal class Swatch(
    val label: String,
    val brush: Brush,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/** Round colour samples with their names, four to a row; the chosen one gets a ring. */
@Composable
internal fun SwatchGrid(swatches: List<Swatch>, columns: Int = 4) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        swatches.chunked(columns).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { swatch -> SwatchItem(swatch, Modifier.weight(1f)) }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SwatchItem(swatch: Swatch, modifier: Modifier) {
    val ring by animateFloatAsState(if (swatch.selected) 1f else 0f, label = "swatch-ring")
    val accent = MaterialTheme.colorScheme.primary
    val page = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = swatch.selected, role = Role.RadioButton, onClick = swatch.onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .drawBehind {
                    if (ring > 0f) {
                        drawCircle(page, size.minDimension / 2f, alpha = ring)
                        drawCircle(
                            accent,
                            size.minDimension / 2f - 1.dp.toPx(),
                            alpha = ring,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                        )
                    }
                }
                .padding(3.dp)
                .clip(CircleShape)
                .background(swatch.brush)
                .border(BorderStroke(1.dp, ink.copy(alpha = 0.25f)), CircleShape)
        )
        Text(
            text = swatch.label,
            style = TextStyle(fontSize = 11.6.sp, fontWeight = if (swatch.selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (swatch.selected) MaterialTheme.colorScheme.onSurface else subColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun solid(color: Color): Brush = SolidColor(color)

internal fun rainbow(): Brush = Brush.sweepGradient(
    listOf(
        Color(0xFFFF453A), Color(0xFFFFD60A), Color(0xFF30D158), Color(0xFF64D2FF),
        Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF453A),
    )
)

internal fun split(first: Color, second: Color): Brush = Brush.linearGradient(
    colorStops = arrayOf(0f to first, 0.5f to first, 0.5f to second, 1f to second),
    start = Offset.Zero,
    end = Offset(100f, 100f),
)

/** A list of options in a sheet; picking one closes the sheet and then reports it. */
@Composable
internal fun <T> ChoiceSheet(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AnfimSheet(title = title, onDismiss = onDismiss) { close ->
        Column(
            Modifier
                .padding(bottom = 10.dp)
                .fillMaxWidth()
                .anfimCard()
        ) {
            options.forEachIndexed { index, (value, label) ->
                if (index > 0) {
                    Box(
                        Modifier
                            .padding(start = 14.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(lineColor())
                    )
                }
                val chosen = value == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = chosen, role = Role.RadioButton) { close { onPick(value) } }
                        .heightIn(min = 54.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = TextStyle(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    RadioMark(chosen)
                }
            }
        }
    }
}

@Composable
internal fun RadioMark(chosen: Boolean) {
    val width by animateFloatAsState(if (chosen) 7f else 2f, label = "radio")
    val ring = if (chosen) MaterialTheme.colorScheme.primary else faintColor()
    Box(
        Modifier
            .size(22.dp)
            .border(BorderStroke(width.dp, ring), CircleShape)
    )
}

/** Asks for one line of text in a sheet. */
@Composable
internal fun TextSheet(
    title: String,
    value: String,
    numeric: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    plain: Boolean = false,
    multiline: Boolean = false,
) {
    AnfimSheet(title = title, onDismiss = onDismiss) { close ->
        var text by remember { mutableStateOf(value) }
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = !multiline,
            minLines = if (multiline) 3 else 1,
            maxLines = if (multiline) 6 else 1,
            textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = when {
                    numeric -> KeyboardType.Number
                    plain -> KeyboardType.Text
                    else -> KeyboardType.Uri
                }
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(innerShape())
                        .background(wellColor())
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) { field() }
            },
        )
        Row(
            modifier = Modifier
                .padding(top = 12.dp, bottom = 4.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetButton(stringResource(R.string.action_cancel), filled = false, modifier = Modifier.weight(1f)) {
                close {}
            }
            SheetButton(stringResource(R.string.action_ok), filled = true, modifier = Modifier.weight(1f)) {
                close { onSave(text.trim()) }
            }
        }
    }
}

@Composable
internal fun SheetButton(
    label: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(innerShape())
            .background(
                when {
                    filled && danger -> MaterialTheme.colorScheme.error
                    filled -> MaterialTheme.colorScheme.primary
                    else -> wellColor()
                }
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = when {
                filled && danger -> MaterialTheme.colorScheme.onError
                filled -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** A row of a single-choice list: icon, name, note and a radio mark. */
@Composable
internal fun ChoiceRow(title: String, subtitle: String?, iconPath: String?, chosen: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconPath != null) {
            IconTile(iconPath)
            Spacer(Modifier.width(12.dp))
        }
        RowTexts(title, subtitle, false, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        RadioMark(chosen)
    }
}

/** A switch kept in the settings storage under [key], for settings other screens read as well. */
@Composable
internal fun StoredSwitch(
    titleRes: Int,
    key: String,
    default: Boolean,
    iconPath: String? = null,
    onChanged: () -> Unit = {},
) {
    var on by remember(key) { mutableStateOf(MmkvManager.decodeSettingsBool(key, default)) }
    SwitchRow(
        title = stringResource(titleRes),
        checked = on,
        iconPath = iconPath,
        onChange = { value ->
            on = value
            MmkvManager.encodeSettings(key, value)
            SettingsChangeManager.notifySettingChanged(key)
            onChanged()
        },
    )
}
