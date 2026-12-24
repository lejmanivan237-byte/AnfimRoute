package com.v2ray.ang.ui.mobile.server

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.settings.ChoiceSheet
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet

/*
 * The fields of the server forms, in the look of the rest of the app. They take the same
 * arguments as the older fields, so a form changes over without touching its logic. A form is one
 * card; every field draws a thin line above itself, and the card hides the one over its first row.
 */

/** The card that holds the fields of a form. */
@Composable
internal fun ServerCard(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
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
) {
    val error = MaterialTheme.colorScheme.error
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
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
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FormLine()
    FormCell(
        label = label,
        value = value.ifEmpty { placeholder },
        isError = isError,
        supportingText = supportingText,
        enabled = enabled,
        chevron = false,
        onClick = { open = true },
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
