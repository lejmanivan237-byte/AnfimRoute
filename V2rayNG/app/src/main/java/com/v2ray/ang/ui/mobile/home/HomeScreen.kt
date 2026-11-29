package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.extension.delay
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.component.ImportMenuContent

/** Everything the home screen draws; actions go back through [MainAction]. */
internal data class HomeScreenState(
    val data: HomeData?,
    val isRunning: Boolean,
    val isConnecting: Boolean,
    val selectedGuid: String?,
    /** Text of the running or finished connection test, if any. */
    val testText: String?,
    /** Subscription being tested or updated, with the line to show under its name. */
    val busyGroupId: String?,
    val busyText: String?,
)

@Composable
internal fun HomeScreen(
    state: HomeScreenState,
    connectionStartedAt: suspend () -> Long,
    connectedSeconds: (Long) -> Long?,
    onAction: (MainAction) -> Unit,
    onShowServers: (groupId: String?) -> Unit,
    onOpenLink: (String) -> Unit,
    bottomPadding: PaddingValues,
) {
    val phase = when {
        state.isRunning -> PowerPhase.CONNECTED
        state.isConnecting -> PowerPhase.CONNECTING
        else -> PowerPhase.DISCONNECTED
    }
    AnfimBackground(connected = state.isRunning) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HomeHeader(onAction)
                Hero(state, phase, connectionStartedAt, connectedSeconds, onAction)
                val data = state.data
                if (data != null) {
                    RouteCard(data.selected, onClick = { onShowServers(null) })
                    data.subscriptions.forEach { subscription ->
                        ProviderCard(
                            subscription = subscription,
                            selectedGuid = state.selectedGuid,
                            busyText = state.busyText.takeIf { state.busyGroupId == subscription.id },
                            onAction = onAction,
                            onShowAll = { onShowServers(subscription.id) },
                            onOpenLink = onOpenLink,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun HomeHeader(onAction: (MainAction) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alignByBaseline(),
                maxLines = 1,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "v${BuildConfig.ANFIM_VERSION}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
                maxLines = 1,
            )
        }
        Box {
            IconButton(
                onClick = { showAdd = true },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(wellColor()),
            ) {
                Icon(
                    painterResource(R.drawable.ic_add_24dp),
                    contentDescription = stringResource(R.string.acc_add),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            DropdownMenu(
                expanded = showAdd,
                onDismissRequest = { showAdd = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.7f).dp),
            ) {
                ImportMenuContent { action ->
                    showAdd = false
                    onAction(action)
                }
            }
        }
    }
}

@Composable
private fun Hero(
    state: HomeScreenState,
    phase: PowerPhase,
    connectionStartedAt: suspend () -> Long,
    connectedSeconds: (Long) -> Long?,
    onAction: (MainAction) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val diameter = min(184.dp, min((configuration.screenWidthDp * 0.55f).dp, (configuration.screenHeightDp * 0.3f).dp))
        .coerceAtLeast(132.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        PowerButton(
            phase = phase,
            diameter = diameter,
            contentDescription = stringResource(if (state.isRunning) R.string.acc_stop else R.string.acc_start),
            onClick = { onAction(MainAction.ToggleService) },
        )
        Spacer(Modifier.height(10.dp))
        StatusLine(phase)
        AnimatedVisibility(
            visible = state.isRunning,
            enter = expandVertically(tween(500)) + fadeIn(tween(450, delayMillis = 120)),
            exit = shrinkVertically(tween(400)) + fadeOut(tween(200)),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ConnectionTimer(state.isRunning, connectionStartedAt, connectedSeconds)
                Column(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .anfimCard()
                        .clickable { onAction(MainAction.TestCurrentServer) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.testText ?: stringResource(R.string.anfim_check_connection),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        AnimatedVisibility(visible = !state.isRunning) {
            Text(
                text = stringResource(
                    when {
                        state.isConnecting -> R.string.anfim_hint_connecting
                        state.selectedGuid.isNullOrEmpty() -> R.string.anfim_hint_no_server
                        else -> R.string.anfim_hint_connect
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun StatusLine(phase: PowerPhase) {
    val dot = when (phase) {
        PowerPhase.CONNECTED -> MaterialTheme.colorScheme.tertiary
        PowerPhase.CONNECTING -> delayColor(300L)
        PowerPhase.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = phase,
            transitionSpec = { (fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 }) togetherWith fadeOut(tween(120)) },
            label = "status",
        ) { current ->
            Text(
                text = stringResource(
                    when (current) {
                        PowerPhase.CONNECTED -> R.string.anfim_status_connected
                        PowerPhase.CONNECTING -> R.string.anfim_status_connecting
                        PowerPhase.DISCONNECTED -> R.string.connection_not_connected
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun ConnectionTimer(
    isRunning: Boolean,
    connectionStartedAt: suspend () -> Long,
    connectedSeconds: (Long) -> Long?,
) {
    var seconds by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        val startedAt = connectionStartedAt()
        while (true) {
            seconds = connectedSeconds(startedAt) ?: -1L
            delay(1000)
        }
    }
    // Without a recorded start (a service started by an older version) no time is shown.
    if (seconds >= 0L) {
        Text(
            text = HomeLogic.formatDuration(seconds),
            fontSize = 34.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
