package com.v2ray.ang.ui.mobile.compose

import androidx.compose.runtime.Composable
import com.v2ray.ang.ui.mobile.server.ServerPickerSheet

/** A server picked by name from a searchable list. */
@Composable
fun ServerSelectListDialog(
    options: List<String>,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String,
    selectedOption: String? = null,
    clearable: Boolean = false,
) {
    ServerPickerSheet(
        title = title,
        options = if (clearable && !selectedOption.isNullOrEmpty()) listOf("") + options else options,
        selected = selectedOption.orEmpty(),
        onPick = onSelected,
        onDismiss = onDismiss,
    )
}
