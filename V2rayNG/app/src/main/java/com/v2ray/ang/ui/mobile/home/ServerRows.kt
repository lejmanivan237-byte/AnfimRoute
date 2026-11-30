package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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

internal val META_STYLE = TextStyle(fontSize = 13.sp, lineHeight = 17.sp)
private val NODE_SHAPE = RoundedCornerShape(13.dp)

/** The selected server as a route from this phone; tapping it opens the server list. */
@Composable
internal fun RouteCard(server: HomeServer?, connected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .clickable(onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(start = 9.dp, top = 9.dp, end = 12.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Node { NodeIcon(AnfimIcons.PHONE) }
        Spacer(Modifier.width(10.dp))
        Wire(connected)
        Spacer(Modifier.width(10.dp))
        Node {
            if (server == null || server.flag.isEmpty()) NodeIcon(AnfimIcons.SERVER)
            else Text(server.flag, fontSize = 21.sp)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        ) {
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
        Icon(
            AnfimIcons.get(AnfimIcons.CHEVRON_RIGHT),
            contentDescription = null,
            tint = faintColor(),
            modifier = Modifier.size(16.dp),
        )
    }
}

/** Dashes from the phone to the server; while connected they flow towards the server. */
@Composable
private fun Wire(connected: Boolean) {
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
    val tint = tintColor()
    val edge = edgeColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InnerShape)
            .background(tint.copy(alpha = tint.alpha * selection))
            .border(BorderStroke(1.5.dp, edge.copy(alpha = edge.alpha * selection)), InnerShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onClick)
                .semantics { this.selected = selected }
                .heightIn(min = 62.dp)
                .padding(start = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Node(
                    if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), NODE_SHAPE)
                    else Modifier
                ) {
                    if (server.flag.isEmpty()) NodeIcon(AnfimIcons.SERVER)
                    else Text(server.flag, fontSize = 21.sp)
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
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
                Text(
                    text = server.name,
                    style = TextStyle(fontSize = 15.7.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = server.protocol,
                    style = META_STYLE,
                    color = subColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Ping(server.delayMillis, testing)
        }
        val menuLabel = stringResource(R.string.acc_more)
        Box(
            modifier = Modifier
                .width(40.dp)
                .heightIn(min = 62.dp)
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
}

/** "38 мс" with four signal bars; an equalizer while the server is being tested. */
@Composable
private fun Ping(delayMillis: Long, testing: Boolean) {
    Row(
        modifier = Modifier.widthIn(min = 54.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (testing) {
            Equalizer()
        } else {
            Text(
                text = when {
                    delayMillis > 0L -> stringResource(R.string.server_test_delay_value, delayMillis)
                    delayMillis < 0L -> "—"
                    else -> stringResource(R.string.anfim_not_tested)
                },
                style = TextStyle(fontSize = 12.8.sp, fontFeatureSettings = "tnum"),
                color = subColor(),
                maxLines = 1,
            )
            if (delayMillis != 0L) {
                Spacer(Modifier.width(6.dp))
                SignalBars(HomeLogic.signalBars(delayMillis), delayColor(delayMillis))
            }
        }
    }
}

@Composable
private fun SignalBars(lit: Int, color: Color) {
    Canvas(Modifier.size(width = 20.dp, height = 14.dp)) {
        val width = 3.5.dp.toPx()
        val gap = 2.dp.toPx()
        // A failed test lights nothing and shows four dim red bars.
        listOf(5, 8, 11, 14).forEachIndexed { index, height ->
            val barHeight = height.dp.toPx()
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
