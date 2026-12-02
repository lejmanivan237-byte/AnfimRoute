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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.LocalAppearance
import com.v2ray.ang.extension.delay
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.main.MainAction

/** Everything the home screen draws; actions go back through [MainAction]. */
internal data class HomeScreenState(
    val data: HomeData?,
    val isRunning: Boolean,
    val isConnecting: Boolean,
    val selectedGuid: String?,
    /** Measured while connected; null when the speed setting is off or nothing was reported yet. */
    val speed: TrafficSpeed?,
    /** Text of the running or finished connection test, if any. */
    val testText: String?,
    /** Subscription being tested or updated, with the line to show under its name. */
    val busyGroupId: String?,
    val busyText: String?,
    /** Subscription whose servers are being tested right now. */
    val testingGroupId: String?,
    /** Results of the latest group test by server GUID; newer than what [data] was built from. */
    val liveDelays: Map<String, Long>,
    /** A connected tunnel is moving to another server. */
    val isSwitching: Boolean,
    val refresh: SubscriptionRefresh?,
    val check: ConnectionCheck?,
)

@Composable
internal fun HomeScreen(
    state: HomeScreenState,
    connectionStartedAt: suspend () -> Long,
    connectedSeconds: (Long) -> Long?,
    onAction: (MainAction) -> Unit,
    onShowServers: (groupId: String?) -> Unit,
    onAdd: () -> Unit,
    onSubscriptionMenu: (HomeSubscription) -> Unit,
    onServerMenu: (guid: String) -> Unit,
    onOpenLink: (String) -> Unit,
    bottomPadding: PaddingValues,
) {
    val phase = when {
        // The service stops and starts again while switching; the screen shows it as connecting.
        state.isSwitching -> PowerPhase.CONNECTING
        state.isRunning -> PowerPhase.CONNECTED
        state.isConnecting -> PowerPhase.CONNECTING
        else -> PowerPhase.DISCONNECTED
    }
    AnfimBackground(connected = state.isRunning || state.isSwitching) {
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
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp),
            ) {
                HomeHeader(onAdd)
                Hero(state, phase, connectionStartedAt, connectedSeconds, onAction)
                val data = state.data
                if (data != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val selected = data.selected?.withLiveDelay(state.liveDelays)
                        val appearance = LocalAppearance.current
                        if (appearance.showRoute) {
                            RouteCard(
                                server = selected,
                                connected = state.isRunning && !state.isSwitching,
                                onClick = { onShowServers(null) },
                            )
                        }
                        if (appearance.showProvider) data.subscriptions.forEach { subscription ->
                            ProviderCard(
                                subscription = subscription,
                                selectedGuid = state.selectedGuid,
                                busyText = state.busyText.takeIf { state.busyGroupId == subscription.id },
                                testing = state.testingGroupId == subscription.id,
                                refresh = state.refresh?.takeIf { it.subscriptionId == subscription.id }?.phase,
                                liveDelays = state.liveDelays,
                                onAction = onAction,
                                onShowAll = { onShowServers(subscription.id) },
                                onMenu = { onSubscriptionMenu(subscription) },
                                onServerMenu = onServerMenu,
                                onOpenLink = onOpenLink,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HomeHeader(onAdd: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val addLabel = stringResource(R.string.acc_add)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alignByBaseline(),
                maxLines = 1,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "v${BuildConfig.ANFIM_VERSION}",
                style = TextStyle(fontSize = 12.8.sp, fontWeight = FontWeight.Medium),
                color = subColor(),
                modifier = Modifier.alignByBaseline(),
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(ink.copy(alpha = 0.075f))
                .border(BorderStroke(1.dp, lineColor()), CircleShape)
                .clickable(onClickLabel = addLabel, role = Role.Button, onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AnfimIcons.get(AnfimIcons.PLUS),
                contentDescription = addLabel,
                tint = ink,
                modifier = Modifier.size(22.dp),
            )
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
    val diameter = min(LocalAppearance.current.orbSize.dp, min((configuration.screenWidthDp * 0.6f).dp, (configuration.screenHeightDp * 0.34f).dp))
        .coerceAtLeast(136.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The button's own box already holds its rings, so these gaps are smaller than they look.
        Spacer(Modifier.height(18.dp))
        PowerButton(
            phase = phase,
            diameter = diameter,
            contentDescription = stringResource(if (state.isRunning) R.string.acc_stop else R.string.acc_start),
            onClick = { onAction(MainAction.ToggleService) },
        )
        Spacer(Modifier.height(10.dp))
        StatusLine(phase, switching = state.isSwitching)
        val live = state.isRunning || state.isSwitching
        AnimatedVisibility(
            visible = live,
            enter = expandVertically(tween(500)) + fadeIn(tween(450, delayMillis = 120)),
            exit = shrinkVertically(tween(400)) + fadeOut(tween(200)),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ConnectionTimer(state.isRunning, connectionStartedAt, connectedSeconds)
                ConnectionStats(state.speed, state.check) {
                    if (state.isRunning) onAction(MainAction.TestCurrentServer)
                }
                TestResult(state.testText)
            }
        }
        AnimatedVisibility(visible = !live) {
            Text(
                text = stringResource(
                    when {
                        state.isConnecting -> R.string.anfim_hint_connecting
                        state.selectedGuid.isNullOrEmpty() -> R.string.anfim_hint_no_server
                        else -> R.string.anfim_hint_connect
                    }
                ),
                style = TextStyle(fontSize = 14.4.sp, lineHeight = 19.sp),
                color = subColor(),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** The full result of the last check: it names the exit country and address when known. */
@Composable
private fun TestResult(text: String?) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(380, delayMillis = 80)) + slideInVertically(tween(420, easing = SettleEasing)) { it / 2 })
                .togetherWith(fadeOut(tween(120)))
        },
        label = "test-result",
    ) { current ->
        if (current != null) {
            Text(
                text = current,
                style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                color = subColor(),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        } else {
            Spacer(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StatusLine(phase: PowerPhase, switching: Boolean) {
    val dot = when (phase) {
        PowerPhase.CONNECTED -> MaterialTheme.colorScheme.tertiary
        PowerPhase.CONNECTING -> delayColor(HomeLogic.SLOW_DELAY_MILLIS)
        PowerPhase.DISCONNECTED -> faintColor()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (phase == PowerPhase.CONNECTED) dot.copy(alpha = 0.22f) else dot.copy(alpha = 0f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
        }
        Spacer(Modifier.width(4.dp))
        AnimatedContent(
            targetState = phase to switching,
            transitionSpec = { (fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 }) togetherWith fadeOut(tween(120)) },
            label = "status",
        ) { (current, moving) ->
            Text(
                text = stringResource(
                    when (current) {
                        PowerPhase.CONNECTED -> R.string.anfim_status_connected
                        PowerPhase.CONNECTING ->
                            if (moving) R.string.anfim_status_switching else R.string.anfim_status_connecting
                        PowerPhase.DISCONNECTED -> R.string.connection_not_connected
                    }
                ),
                style = TextStyle(fontSize = 16.3.sp, fontWeight = FontWeight(650)),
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
            style = TextStyle(fontSize = 35.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Download and upload speed, when the service measures them, and the connection check. */
@Composable
private fun ConnectionStats(speed: TrafficSpeed?, check: ConnectionCheck?, onTest: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(innerShape())
            .background(cardColor())
            .border(BorderStroke(1.dp, lineColor()), innerShape()),
    ) {
        if (speed != null) {
            SpeedCell(speed.download, "↓")
            CellDivider()
            SpeedCell(speed.upload, "↑")
            CellDivider()
        }
        CheckCell(check, onTest)
    }
}

@Composable
private fun RowScope.SpeedCell(bytesPerSecond: Long, arrow: String) {
    // "1.5 MB" becomes the large number and, under it, the arrow with the unit.
    val traffic = bytesPerSecond.toTrafficString()
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = traffic.substringBeforeLast(' '),
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight(650), fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = "$arrow ${traffic.substringAfterLast(' ')}/s",
            style = TextStyle(fontSize = 11.5.sp),
            color = subColor(),
            maxLines = 1,
        )
    }
}

@Composable
private fun CellDivider() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(lineColor())
    )
}
