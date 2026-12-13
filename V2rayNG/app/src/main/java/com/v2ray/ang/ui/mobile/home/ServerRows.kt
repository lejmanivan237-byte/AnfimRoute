package com.v2ray.ang.ui.mobile.home

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.LocalAppearance

internal val META_STYLE = TextStyle(fontSize = 13.sp, lineHeight = 17.sp)
private val NODE_SHAPE = RoundedCornerShape(13.dp)

/**
 * The selected server as a route from this phone; tapping it opens the server list. Picking another
 * server moves the card over to it.
 */
@Composable
internal fun RouteCard(
    server: HomeServer?,
    connected: Boolean,
    onClick: () -> Unit,
) {
    // Survives scrolling and tab changes, so only a real change of server is animated.
    var shownGuid by rememberSaveable { mutableStateOf(server?.guid) }
    val pop = remember { Animatable(1f) }
    val dart = remember { Animatable(1f) }
    LaunchedEffect(server?.guid) {
        val guid = server?.guid ?: return@LaunchedEffect
        if (guid == shownGuid) return@LaunchedEffect
        shownGuid = guid
        pop.snapTo(1f)
        dart.snapTo(0f)
        // A light travels down the wire and the new server pops up when it arrives.
        dart.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        pop.snapTo(0.4f)
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 340f))
    }
    val ring = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(start = 9.dp, top = 9.dp, end = 12.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Node { NodeIcon(AnfimIcons.PHONE) }
            Spacer(Modifier.width(10.dp))
            Wire(connected) { dart.value }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.drawBehind {
                    val spread = pop.value
                    if (spread < 0.99f) {
                        drawCircle(ring.copy(alpha = (1f - spread).coerceIn(0f, 1f)), size.minDimension * (0.4f + spread * 0.6f))
                    }
                }
            ) {
                Node(
                    Modifier.graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                ) {
                    AnimatedContent(
                        targetState = shownFlag(server?.flag.orEmpty()),
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                        contentAlignment = Alignment.Center,
                        label = "route-flag",
                    ) { flag ->
                        if (flag.isEmpty()) NodeIcon(AnfimIcons.SERVER) else Text(flag, fontSize = 21.sp)
                    }
                }
            }
            AnimatedContent(
                targetState = server,
                transitionSpec = {
                    (slideInHorizontally(tween(460, delayMillis = 140, easing = SettleEasing)) { it / 3 } +
                            fadeIn(tween(380, delayMillis = 140)))
                        .togetherWith(slideOutHorizontally(tween(240)) { -it / 4 } + fadeOut(tween(180)))
                },
                // A new ping of the same server only updates the text.
                contentKey = { it?.guid },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                label = "route-name",
            ) { current ->
                RouteTitle(current)
            }
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_RIGHT),
                contentDescription = null,
                tint = faintColor(),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun RouteTitle(server: HomeServer?) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = server?.name ?: stringResource(R.string.anfim_no_server),
            style = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (server != null) {
            val delay = if (server.delayMillis > 0L) {
                ", " + stringResource(R.string.server_test_delay_value, server.delayMillis)
            } else ""
            Text(
                text = server.protocol + delay,
                style = META_STYLE,
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Dashes from the phone to the server; while connected they flow towards the server. */
@Composable
private fun Wire(connected: Boolean, dart: () -> Float) {
    val light = MaterialTheme.colorScheme.primary
    val color = if (connected) MaterialTheme.colorScheme.primary else faintColor()
    // Only a connected route runs an animation, so an idle screen draws nothing.
    val phase = if (connected) {
        val flow = rememberInfiniteTransition(label = "wire")
        val value by flow.animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "dash")
        value
    } else 0f
    Canvas(Modifier.size(width = 34.dp, height = 2.dp)) {
        val dash = (if (connected) 5.dp else 4.dp).toPx()
        val period = 9.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = size.height,
            cap = StrokeCap.Butt,
            // 18 dp, two periods, each 0.7 seconds.
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, period - dash), -phase * period * 2f),
        )
        val position = dart()
        if (position > 0f && position < 1f) {
            val head = Offset(size.width * position, size.height / 2f)
            drawCircle(light.copy(alpha = 0.3f), 6.dp.toPx(), head)
            drawCircle(light, 3.dp.toPx(), head)
        }
    }
}

@Composable
private fun Node(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(NODE_SHAPE)
            .background(wellColor()),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun NodeIcon(path: String) {
    Icon(
        AnfimIcons.get(path),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(20.dp),
    )
}

/** The flag of a server, or nothing when flags are switched off. */
@Composable
private fun shownFlag(flag: String): String = if (LocalAppearance.current.showFlags) flag else ""

/** A line between rows; [inset] starts it after the flag. */
@Composable
internal fun RowLine(inset: Boolean) {
    Box(
        Modifier
            .padding(start = if (inset) 64.dp else 0.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(lineColor())
    )
}

/** One server: flag, name, protocol, latency and the menu of the server. */
@Composable
internal fun ServerRow(
    server: HomeServer,
    selected: Boolean,
    testing: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(300), label = "selection")
    // Pops in on a newly picked server; a row that starts out selected shows its mark at once.
    val mark = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected) {
        if (selected) mark.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f)) else mark.snapTo(0f)
    }
    val tint = tintColor()
    val edge = edgeColor()
    val compact = LocalAppearance.current.compact
    // A server that did not answer fades, so it reads as out of the running.
    val dim by animateFloatAsState(
        targetValue = if (server.delayMillis < 0L && !testing) 0.5f else 1f,
        animationSpec = tween(400),
        label = "dim",
    )
    // When the answer arrives a soft light runs across the row.
    val sweepHistory = remember { PingHistory() }
    val sweep = remember(testing) { Animatable(if (!testing && sweepHistory.measured) 0f else 1f) }
    LaunchedEffect(sweep) {
        sweepHistory.measured = testing
        if (sweep.value < 1f) sweep.animateTo(1f, tween(780, easing = LinearOutSlowInEasing))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = dim }
            .clip(innerShape())
            .background(tint.copy(alpha = tint.alpha * selection))
            .border(BorderStroke(1.5.dp, edge.copy(alpha = edge.alpha * selection)), innerShape())
            .drawWithContent {
                drawContent()
                val progress = sweep.value
                if (progress < 1f) {
                    val reach = 140.dp.toPx()
                    val x = -reach + (size.width + reach * 2f) * progress
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                            startX = x - reach,
                            endX = x + reach,
                        ),
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onClick)
                .semantics { this.selected = selected }
                .heightIn(min = if (compact) 48.dp else 62.dp)
                .padding(start = 12.dp, top = if (compact) 5.dp else 9.dp, bottom = if (compact) 5.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Node(
                    if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), NODE_SHAPE)
                    else Modifier
                ) {
                    val flag = shownFlag(server.flag)
                    if (flag.isEmpty()) NodeIcon(AnfimIcons.SERVER) else Text(flag, fontSize = 21.sp)
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .graphicsLayer {
                                scaleX = mark.value
                                scaleY = mark.value
                            }
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(cardColor().copy(alpha = 1f))
                            .padding(1.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "✓",
                            style = TextStyle(fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp)
            ) {
                ServerName(server)
                if (!compact) {
                    Text(
                        text = server.protocol,
                        style = META_STYLE,
                        color = subColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Ping(server.delayMillis, testing)
        }
        MenuDots(onMenu, Modifier.heightIn(min = if (compact) 48.dp else 62.dp))
    }
}

/** The same server as a tile of the two column list: flag and latency above the name. */
@Composable
internal fun ServerTile(
    server: HomeServer,
    selected: Boolean,
    testing: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(300), label = "selection")
    val tint = tintColor()
    val edge = edgeColor()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .anfimCard()
            .background(tint.copy(alpha = tint.alpha * selection))
            .border(BorderStroke(1.5.dp, edge.copy(alpha = edge.alpha * selection)), cardShape())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .semantics { this.selected = selected }
                .padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Node(
                    if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), NODE_SHAPE)
                    else Modifier
                ) {
                    val flag = shownFlag(server.flag)
                    if (flag.isEmpty()) NodeIcon(AnfimIcons.SERVER) else Text(flag, fontSize = 21.sp)
                }
                Spacer(Modifier.weight(1f))
                Ping(server.delayMillis, testing)
            }
            Spacer(Modifier.height(8.dp))
            ServerName(server, minLines = 2)
            Text(
                text = server.protocol,
                style = META_STYLE,
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 24.dp),
            )
        }
        MenuDots(
            onMenu,
            Modifier
                .align(Alignment.BottomEnd)
                .heightIn(min = 40.dp),
        )
    }
}

@Composable
private fun ServerName(server: HomeServer, minLines: Int = 1) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (server.favorite) {
            // The star pops in when a server is added to favorites.
            val pop = remember { Animatable(0.2f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f)) }
            Icon(
                AnfimIcons.get(AnfimIcons.STAR),
                contentDescription = stringResource(R.string.anfim_favorite),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = server.name,
            style = TextStyle(fontSize = 15.7.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            minLines = minLines,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuDots(onMenu: () -> Unit, modifier: Modifier = Modifier) {
    val menuLabel = stringResource(R.string.acc_more)
    Box(
        modifier = modifier
            .width(40.dp)
            .clickable(role = Role.Button, onClick = onMenu),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AnfimIcons.get(AnfimIcons.MORE, 3f),
            contentDescription = menuLabel,
            tint = subColor(),
            modifier = Modifier.size(19.dp),
        )
    }
}

/** "38 мс" with four signal bars; an equalizer while the server is being tested. */
@Composable
private fun Ping(delayMillis: Long, testing: Boolean) {
    // A result that has just been measured pops in and its bars grow one after another.
    val history = remember { PingHistory() }
    val land = remember(testing) { Animatable(if (!testing && history.measured) 0f else 1f) }
    LaunchedEffect(land) {
        history.measured = testing
        if (land.value < 1f) land.animateTo(1f, tween(520, easing = SettleEasing))
    }
    Row(
        modifier = Modifier.widthIn(min = 54.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (testing) {
            Equalizer()
        } else {
            // The figure counts up to the answer as it lands.
            val shown = if (delayMillis > 0L && land.value < 1f) {
                maxOf(1L, (delayMillis * land.value).toLong())
            } else {
                delayMillis
            }
            Text(
                text = when {
                    delayMillis > 0L -> stringResource(R.string.server_test_delay_value, shown)
                    delayMillis < 0L -> "—"
                    else -> stringResource(R.string.anfim_not_tested)
                },
                style = TextStyle(fontSize = 12.8.sp, fontFeatureSettings = "tnum"),
                color = subColor(),
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    alpha = land.value
                    translationY = (1f - land.value) * 6.dp.toPx()
                },
            )
            if (delayMillis != 0L) {
                Spacer(Modifier.width(6.dp))
                SignalBars(HomeLogic.signalBars(delayMillis), delayColor(delayMillis)) { land.value }
            }
        }
    }
}

/** Remembers that a row was being measured, without causing a recomposition of its own. */
private class PingHistory {
    var measured = false
}

@Composable
private fun SignalBars(lit: Int, color: Color, grown: () -> Float) {
    Canvas(Modifier.size(width = 20.dp, height = 14.dp)) {
        val width = 3.5.dp.toPx()
        val gap = 2.dp.toPx()
        val progress = grown()
        // A failed test lights nothing and shows four dim red bars.
        listOf(5, 8, 11, 14).forEachIndexed { index, height ->
            val rise = (progress * 1.45f - index * 0.15f).coerceIn(0f, 1f)
            val barHeight = height.dp.toPx() * (0.15f + 0.85f * rise)
            drawRoundRect(
                color = if (index < lit) color else color.copy(alpha = 0.2f),
                topLeft = Offset(index * (width + gap), size.height - barHeight),
                size = Size(width, barHeight),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun Equalizer() {
    val label = stringResource(R.string.connection_test_testing)
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "equalizer")
    val levels = List(4) { index ->
        transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(525),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(index * 120),
            ),
            label = "bar$index",
        )
    }
    Canvas(
        Modifier
            .size(width = 21.dp, height = 15.dp)
            .semantics { contentDescription = label }
    ) {
        val width = 3.dp.toPx()
        val gap = 3.dp.toPx()
        levels.forEachIndexed { index, level ->
            val height = size.height * level.value
            drawRoundRect(
                color = color.copy(alpha = 0.4f + 0.6f * level.value),
                topLeft = Offset(index * (width + gap), (size.height - height) / 2f),
                size = Size(width, height),
                cornerRadius = CornerRadius(width),
            )
        }
    }
}
