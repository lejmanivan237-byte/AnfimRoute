package com.v2ray.ang.ui.mobile

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import com.v2ray.ang.ui.mobile.home.faintColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.v2ray.ang.R
import com.v2ray.ang.dto.AppInfo
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.anfimCardSlice
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.servers.ServersSearch
import com.v2ray.ang.ui.mobile.settings.AnfimSwitch
import com.v2ray.ang.ui.mobile.settings.BackLink
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.util.AppIconFetcher

/** One entry of a menu that rises from the bottom. */
internal class SheetAction(val label: String, val onClick: () -> Unit)

/** A menu of actions as a sheet. The sheet closes first, then the chosen action runs. */
@Composable
internal fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    AnfimSheet(title = title, onDismiss = onDismiss) { close ->
        val rows = actions.map { action ->
            val row: @Composable () -> Unit = {
                SettingsRow(
                    title = action.label,
                    onClick = { close { action.onClick() } },
                    chevron = false,
                )
            }
            row
        }
        SettingsGroup(rows)
    }
}

/**
 * The page of a list of installed apps: a back link, the title with its menu button, a search
 * field, and the apps in one card, each with a switch. [header] goes above the apps and scrolls
 * with them.
 */
@Composable
internal fun AppListPage(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    isLoading: Boolean,
    apps: List<AppInfo>,
    searchQuery: String,
    onSearch: (String) -> Unit,
    isChecked: (String) -> Boolean,
    onToggle: (String) -> Unit,
    onMenu: () -> Unit,
    header: (@Composable () -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
            ) {
                BackLink(backLabel, onBack)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    SubAction(
                        iconPath = AnfimIcons.MORE,
                        description = stringResource(R.string.acc_more),
                        onClick = onMenu,
                    )
                }
                if (isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                ServersSearch(
                    query = searchQuery,
                    onQueryChange = onSearch,
                    placeholder = stringResource(R.string.menu_item_search),
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = navigationBottom + 24.dp),
                ) {
                    if (header != null) {
                        item(key = "header") {
                            Column(Modifier.padding(bottom = 14.dp)) { header() }
                        }
                    }
                    itemsIndexed(items = apps, key = { _, app -> app.packageName }) { index, app ->
                        AppRow(
                            app = app,
                            checked = isChecked(app.packageName),
                            first = index == 0,
                            last = index == apps.lastIndex,
                            onToggle = { onToggle(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}

/** An app with its icon and package name, and a switch; the rows of a list join into one card. */
@Composable
private fun AppRow(
    app: AppInfo,
    checked: Boolean,
    first: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
) {
    val context = LocalContext.current
    val model = remember(app.packageName) {
        ImageRequest.Builder(context)
            .data("appicon:${app.packageName}")
            .fetcherFactory(AppIconFetcher.Factory(context))
            .build()
    }
    val line = lineColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCardSlice(first = first, last = last)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .drawBehind {
                if (!first) {
                    drawLine(line, Offset(14.dp.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
                }
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Fit,
            error = painterResource(R.drawable.ic_image_24dp),
            fallback = painterResource(R.drawable.ic_image_24dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appName,
                style = TextStyle(fontSize = 15.4.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        AnfimSwitch(checked)
    }
}

/** A note that shows two lines and opens fully when touched, its arrow turning as it does. */
@Composable
internal fun CollapsibleNote(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (open) 180f else 0f, tween(260), label = "note-arrow")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { open = !open }
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
            color = subColor(),
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
            contentDescription = null,
            tint = faintColor(),
            modifier = Modifier
                .padding(start = 8.dp, top = 2.dp)
                .size(16.dp)
                .rotate(arrow),
        )
    }
}
