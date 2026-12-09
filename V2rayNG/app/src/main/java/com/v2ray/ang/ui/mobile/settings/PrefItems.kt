package com.v2ray.ang.ui.mobile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.SettleEasing
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor

/*
 * The preferences of the general settings page, in the look of the rest of the app. They take
 * the same arguments as the older rows, so a page can change over without touching its logic.
 * Every row draws a thin line above itself; the card hides the one over its first row.
 */

/** A titled group of preferences that folds away: the arrow turns, the card slides. */
@Composable
internal fun PrefSection(
    title: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        animationSpec = tween(300, easing = SettleEasing),
        label = "section-arrow",
    )
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { onExpandedChange(!expanded) }
                .padding(start = 14.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = TextStyle(fontSize = 13.4.sp, fontWeight = FontWeight.SemiBold),
                color = subColor(),
                modifier = Modifier.weight(1f),
            )
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
                contentDescription = null,
                tint = faintColor(),
                modifier = Modifier
                    .size(16.dp)
                    .rotate(arrow),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(300, easing = SettleEasing)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(150)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .anfimCard()
            ) {
                // Moved up by the thickness of the line over the first row, which the card clips.
                Column(Modifier.offset(y = (-1).dp)) { content() }
            }
        }
    }
}

@Composable
private fun PrefLine() {
    Box(
        Modifier
            .padding(start = 14.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(lineColor())
    )
}

@Composable
internal fun PrefSwitch(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    PrefLine()
    SwitchRow(
        title = title,
        checked = checked,
        onChange = onCheckedChange,
        subtitle = summary,
        enabled = enabled,
    )
}

/** A row that shows its value and opens a sheet to change it. */
@Composable
internal fun PrefEdit(
    title: String,
    value: String,
    onValueChanged: (String) -> Unit,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardNumber: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = when {
        value.isEmpty() -> null
        isPassword -> "••••••"
        else -> value
    }
    PrefLine()
    SettingsRow(title = title, onClick = { open = true }, value = shown, enabled = enabled)
    if (open) {
        TextSheet(
            title = title,
            value = value,
            numeric = keyboardNumber,
            plain = !keyboardNumber,
            onSave = onValueChanged,
            onDismiss = { open = false },
        )
    }
}

/** A row that shows the chosen entry and opens a list of the others. */
@Composable
internal fun PrefList(
    title: String,
    entries: List<String>,
    values: List<String>,
    selectedValue: String,
    onSelected: (String) -> Unit,
    enabled: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val options = values.zip(entries)
    val current = options.firstOrNull { it.first == selectedValue } ?: options.firstOrNull()
    PrefLine()
    SettingsRow(title = title, onClick = { open = true }, value = current?.second, enabled = enabled)
    if (open) {
        ChoiceSheet(
            title = title,
            options = options,
            selected = current?.first ?: selectedValue,
            onPick = onSelected,
            onDismiss = { open = false },
        )
    }
}

/** A row that only leads somewhere. */
@Composable
internal fun PrefMenu(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    PrefLine()
    SettingsRow(title = title, onClick = onClick, subtitle = subtitle)
}
