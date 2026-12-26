package com.v2ray.ang.ui.mobile.server

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.SubAction
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.BackLink

/** The top of a server editor: the way back, the title, and the buttons to delete and save. */
@Composable
internal fun EditorHeader(
    title: String,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: () -> Unit,
    backLabel: String = stringResource(R.string.anfim_tab_servers),
) {
    Column(Modifier.fillMaxWidth()) {
        BackLink(backLabel, onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onDelete != null) {
                SubAction(
                    iconPath = AnfimIcons.TRASH,
                    description = stringResource(R.string.acc_delete),
                    onClick = onDelete,
                    danger = true
                )
                Spacer(Modifier.width(8.dp))
            }
            SubAction(
                iconPath = AnfimIcons.CHECK,
                description = stringResource(R.string.acc_save),
                onClick = onSave
            )
        }
    }
}

/** A server editor that scrolls as a whole. */
@Composable
internal fun EditorPage(
    title: String,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = navigationBottom + 24.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            ) {
                EditorHeader(
                    title = title,
                    onBack = onBack,
                    onDelete = onDelete,
                    onSave = {
                        onSave()
                        attempt++
                    }
                )
                CompositionLocalProvider(LocalSaveAttempt provides attempt) {
                    content()
                }
            }
        }
    }
}
