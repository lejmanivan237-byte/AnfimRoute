package com.v2ray.ang.ui.mobile.server

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.SettleEasing
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.wellColor
import com.v2ray.ang.ui.mobile.settings.ChoiceSheet
import com.v2ray.ang.ui.mobile.settings.RadioMark
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet

/*
 * The fields of the server forms, in the look of the rest of the app. They take the same
 * arguments as the older fields, so a form changes over without touching its logic. A form is one
 * card; every field draws a thin line above itself, and the card hides the one over its first row.
 */

/** Counts the presses of save, so that a field still in error draws attention every time. */
internal val LocalSaveAttempt = compositionLocalOf { 0 }

/** The sideways shift, in dp, of a field that was found wrong by the latest press of save. */
@Composable
private fun rememberShake(isError: Boolean): Animatable<Float, AnimationVector1D> {
    val attempt = LocalSaveAttempt.current
    val shift = remember { Animatable(0f) }
    val seen = remember { intArrayOf(attempt) }
    LaunchedEffect(attempt) {
        if (attempt != seen[0]) {
            seen[0] = attempt
            if (isError) {
                shift.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 420
                        (-10f) at 60
                        9f at 130
                        (-7f) at 200
                        5f at 270
                        (-2f) at 340
                    },
                )
            }
        }
    }
    return shift
}

/** The content of an editor comes up into place once, as the screen opens. */
@Composable
internal fun Modifier.riseIn(): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        shown = true
        progress.animateTo(1f, tween(durationMillis = 320, easing = SettleEasing))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 18.dp.toPx()
    }
}

/** The card that holds the fields of a form. */
@Composable
internal fun ServerCard(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .riseIn()
            .fillMaxWidth()
            // Fields that come and go with the transport or security type move the card smoothly.
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f))
            .anfimCard()
    ) {
        // Moved up by the thickness of the line over the first row, which the card clips.
        Column(Modifier.offset(y = (-1).dp)) { content() }
    }
}

@Composable
private fun FormLine() {
    Box(
        Modifier
            .padding(start = 14.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(lineColor())
    )
}

/** The title of a part of a form. */
@Composable
internal fun FormHeader(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
        color = subColor(),
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp),
    )
}

/** A field as a cell: its label small above, its value below. Touching it lets the value be changed. */
@Composable
private fun FormCell(
    label: String,
    value: String?,
    isError: Boolean,
    supportingText: String?,
    enabled: Boolean,
    chevron: Boolean,
    onClick: () -> Unit,
    errorText: String? = null,
) {
    val error = MaterialTheme.colorScheme.error
    val shake = rememberShake(isError)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { translationX = shake.value.dp.toPx() }
        ) {
            Text(
                text = label,
                style = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                color = if (isError) error else subColor(),
            )
            Text(
                text = value ?: "—",
                style = TextStyle(fontSize = 15.5.sp, lineHeight = 21.sp),
                color = when {
                    isError -> error
                    value == null -> faintColor()
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            AnimatedVisibility(
                visible = isError && errorText != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Text(
                    text = errorText.orEmpty(),
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                    color = error,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                    color = if (isError) error else faintColor(),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        if (chevron) {
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
                contentDescription = null,
                tint = faintColor(),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(16.dp),
            )
        }
    }
}

/** A text field: the value is changed in a sheet that rises over the keyboard. */
@Composable
internal fun ServerTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    maxLines: Int = 5,
    isError: Boolean = false,
    supportingText: String? = null,
    multiline: Boolean = false,
    errorText: String? = null,
) {
    // The flag stays up until the next save, so the mark goes as soon as the value is filled in.
    val invalid = isError && (value.isBlank() || keyboardType == KeyboardType.Number && (value.toIntOrNull() ?: 0) <= 0)
    var open by rememberSaveable { mutableStateOf(false) }
    FormLine()
    FormCell(
        label = label,
        value = value.ifEmpty { placeholder },
        isError = invalid,
        supportingText = supportingText,
        enabled = enabled,
        chevron = false,
        onClick = { open = true },
        errorText = errorText ?: stringResource(R.string.anfim_error_required),
    )
    if (open) {
        TextSheet(
            title = label,
            value = value,
            numeric = keyboardType == KeyboardType.Number,
            plain = keyboardType == KeyboardType.Text,
            multiline = multiline,
            onSave = onValueChange,
            onDismiss = { open = false },
        )
    }
}

/** A choice from a list: the value is picked in a sheet. */
@Composable
internal fun ServerChoiceField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    enabled: Boolean = true,
    placeholder: String? = null,
    supportingText: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FormLine()
    FormCell(
        label = label,
        value = value.ifEmpty { placeholder },
        isError = false,
        supportingText = supportingText,
        enabled = enabled,
        chevron = true,
        onClick = { open = true },
    )
    if (open) {
        ChoiceSheet(
            title = label,
            options = options.map { it to it.ifEmpty { "—" } },
            selected = value,
            onPick = onValueChange,
            onDismiss = { open = false },
        )
    }
}

/** A switch with its title. */
@Composable
internal fun ServerSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FormLine()
    SwitchRow(title = title, checked = checked, onChange = onCheckedChange)
}

/** A line that does something when touched. */
@Composable
internal fun FormAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    FormLine()
    SettingsRow(
        title = label,
        iconPath = AnfimIcons.CLOUD,
        enabled = enabled,
        onClick = onClick,
        chevron = false,
    )
}

/** A choice from a long list, found by typing. The empty option clears the value. */
@Composable
internal fun ServerPickerField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FormLine()
    FormCell(
        label = label,
        value = value.ifEmpty { placeholder },
        isError = false,
        supportingText = null,
        enabled = true,
        chevron = true,
        onClick = { open = true },
    )
    if (open) {
        ServerPickerSheet(
            title = label,
            options = listOf("") + options,
            selected = value,
            onPick = onValueChange,
            onDismiss = { open = false },
        )
    }
}

@Composable
internal fun ServerPickerSheet(
    title: String,
    options: List<String>,
    selected: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AnfimSheet(title = title, onDismiss = onDismiss) { close ->
        var query by rememberSaveable { mutableStateOf("") }
        val found = remember(options, query) {
            options.filter { query.isBlank() || it.contains(query.trim(), ignoreCase = true) }
        }
        val searchLabel = stringResource(R.string.menu_item_search)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(innerShape())
                        .background(wellColor())
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    if (query.isEmpty()) {
                        Text(searchLabel, style = TextStyle(fontSize = 16.sp), color = faintColor())
                    }
                    field()
                }
            },
        )
        // The empty row only clears the choice, so it does not count as a server.
        if (found.none { it.isNotEmpty() }) {
            Text(
                text = stringResource(R.string.anfim_no_suitable_servers),
                style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
                color = subColor(),
                modifier = Modifier.padding(start = 2.dp, bottom = 12.dp),
            )
        }
        if (found.isNotEmpty()) LazyColumn(
            Modifier
                .padding(bottom = 10.dp)
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .anfimCard()
        ) {
            itemsIndexed(found) { index, option ->
                if (index > 0) FormLine()
                val chosen = option == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = chosen, role = Role.RadioButton) {
                            onPick(option)
                            close {}
                        }
                        .heightIn(min = 54.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = option.ifEmpty { "—" },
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
