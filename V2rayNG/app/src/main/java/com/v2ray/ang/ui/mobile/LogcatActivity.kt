package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.anfimCardSlice
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.settings.BackLink
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontFamily
import com.v2ray.ang.ui.mobile.servers.ServersSearch
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.ItemDivider
import com.v2ray.ang.ui.mobile.compose.NavigationBarsBottomPadding
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.LogcatViewModel
import kotlinx.coroutines.launch

class LogcatActivity : BaseComponentActivity() {
    private val viewModel: LogcatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is LogcatViewModel.LogcatViewModelEvent.ShareLogcat -> {
                            handleShareLogcat(event.uri, event.title)
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        LogcatScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onShareLogcat = { viewModel.shareLogcat(cacheDir) }
        )
    }

    private fun handleShareLogcat(uri: Uri, title: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(contentResolver, title, uri)
        }

        startActivity(
            Intent.createChooser(
                shareIntent,
                getString(R.string.logcat_share)
            )
        )
    }
}

@Composable
fun LogcatScreen(
    viewModel: LogcatViewModel,
    onBackClick: () -> Unit,
    onShareLogcat: () -> Unit
) {
    val context = LocalContext.current
    val logs by viewModel.logEntries.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    var showMenu by remember { mutableStateOf(false) }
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
                BackLink(stringResource(R.string.title_settings), onBackClick)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.title_logcat),
                        style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    SubAction(
                        iconPath = AnfimIcons.REFRESH,
                        description = stringResource(R.string.acc_refresh),
                        onClick = { viewModel.loadLogcat() },
                    )
                    Spacer(Modifier.width(8.dp))
                    SubAction(
                        iconPath = AnfimIcons.MORE,
                        description = stringResource(R.string.acc_more),
                        onClick = { showMenu = true },
                    )
                }
                if (isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                ServersSearch(
                    query = searchQuery,
                    placeholder = stringResource(R.string.menu_item_search),
                ) { viewModel.filter(it) }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = navigationBottom + 24.dp),
                ) {
                    itemsIndexed(items = logs, key = { _, log -> log.key }) { index, log ->
                        LogcatItem(
                            log = log.text,
                            first = index == 0,
                            last = index == logs.lastIndex,
                            onLongClick = { Utils.setClipboard(context, log.text) },
                        )
                    }
                }
            }
        }
    }

    if (showMenu) {
        ActionSheet(
            title = stringResource(R.string.title_logcat),
            actions = listOf(
                SheetAction(stringResource(R.string.acc_copy_log)) { viewModel.copyLogcat() },
                SheetAction(stringResource(R.string.acc_share_log)) { onShareLogcat() },
                SheetAction(stringResource(R.string.acc_clear_log)) { viewModel.clearLogcat() },
            ),
            onDismiss = { showMenu = false },
        )
    }
}

/** The colors of the levels of a log line: errors red, warnings amber, the rest grey. */
@Composable
private fun levelColor(level: Char): Color = when (level) {
    'E', 'F' -> MaterialTheme.colorScheme.error
    'W' -> Color(0xFFF5B942)
    else -> subColor()
}

/**
 * One line of the log: the level as a small colored mark, the tag, and the dimmed time, with the
 * text below in a typewriter font. A long press copies it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LogcatItem(log: String, first: Boolean, last: Boolean, onLongClick: () -> Unit) {
    val parts = log.split("):", limit = 2)
    val head = parts.first().split("(", limit = 2).first().trim()
    val content = if (parts.size > 1) parts.last().trim() else ""
    // "12-18 17:07:51.421 W/tag": the date and time, then the level and the tag.
    val words = head.split(" ", limit = 3)
    val structured = words.size == 3 && words[2].length > 2 && words[2][1] == '/'
    val time = if (structured) words[1] else ""
    val prefixLevel = if (structured) words[2][0] else null
    // The core writes its own level into the text, while Android may file the same line lower.
    val level = when {
        prefixLevel == 'F' -> prefixLevel
        log.contains("[Error]") -> 'E'
        log.contains("[Warning]") -> 'W'
        else -> prefixLevel
    }
    val tag = if (structured) words[2].substring(2) else head
    val line = lineColor()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCardSlice(first = first, last = last)
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
            .drawBehind {
                if (!first) {
                    drawLine(line, Offset(14.dp.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (level != null) {
                val tone = levelColor(level)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(tone.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = level.toString(),
                        style = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
                        color = tone,
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = tag,
                style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (time.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = time,
                    style = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
                    color = faintColor(),
                    maxLines = 1,
                )
            }
        }
        if (content.isNotEmpty()) {
            Text(
                text = content,
                style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
