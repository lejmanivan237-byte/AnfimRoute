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
) {
    ServerPickerSheet(
        title = title,
        options = options,
        selected = selectedOption.orEmpty(),
        onPick = onSelected,
        onDismiss = onDismiss,
    )
}
