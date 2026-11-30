package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.extension.toTrafficString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STAGGER_LOADING_MILLIS = 90
private const val STAGGER_ARRIVAL_MILLIS = 55L

/**
 * Wraps a server row while its subscription updates: the row dims and a glint passes over it,
 * then, once the new data is in, it slides into place. [index] staggers neighbouring rows.
 */
@Composable
internal fun RefreshEffect(phase: RefreshPhase?, index: Int, content: @Composable () -> Unit) {
    val glint = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val arrive = remember { Animatable(1f) }
    val flash = remember { Animatable(1f) }
    LaunchedEffect(phase) {
        if (phase != RefreshPhase.DONE) {
            arrive.snapTo(1f)
            flash.snapTo(1f)
            return@LaunchedEffect
        }
        arrive.snapTo(0f)
        flash.snapTo(0f)
        delay(index * STAGGER_ARRIVAL_MILLIS)
        launch { arrive.animateTo(1f, tween(430, easing = SettleEasing)) }
        flash.animateTo(1f, tween(750, easing = LinearOutSlowInEasing))
    }
    var soak: State<Float>? = null
    var pass: State<Float>? = null
    // The endless animations exist only while loading, so a quiet list draws nothing.
    if (phase == RefreshPhase.LOADING) {
        val loading = rememberInfiniteTransition(label = "refresh")
        val offset = StartOffset(index * STAGGER_LOADING_MILLIS)
        soak = loading.animateFloat(
            initialValue = 0.75f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse, offset),
            label = "soak",
        )
        pass = loading.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1150), initialStartOffset = offset),
            label = "pass",
        )
    }
    Box(
        Modifier.drawWithContent {
            drawContent()
            val position = pass?.value ?: flash.value
            if (position > 0f && position < 1f) glintAt(position, glint)
        }
    ) {
        Box(
            Modifier.graphicsLayer {
                alpha = soak?.value ?: (0.25f + 0.75f * arrive.value)
                translationX = (1f - arrive.value) * 18.dp.toPx()
            }
        ) { content() }
    }
}

private fun DrawScope.glintAt(position: Float, color: Color) {
    val half = size.width * 0.22f
    val center = -half + (size.width + half * 2f) * position
    clipRect {
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.5f to color,
                1f to Color.Transparent,
                startX = center - half,
                endX = center + half,
            )
        )
    }
}

/**
 * Download and upload over the last minute and a half, flowing to the left as samples arrive.
 * Every point is a measurement of the service; before the first one the plot is flat.
 */
@Composable
internal fun TrafficGraph(history: List<TrafficSpeed>, modifier: Modifier = Modifier) {
    val down = MaterialTheme.colorScheme.primary
    val up = MaterialTheme.colorScheme.tertiary
    val grid = lineColor()
    val last = history.lastOrNull()
    // The newest point enters from the right edge during the time until the next sample.
    // A new Animatable per sample already starts shifted, so the first frame does not jump.
    val shift = remember(history) { Animatable(if (history.size < 2) 0f else 1f) }
    LaunchedEffect(shift) { shift.animateTo(0f, tween(3000, easing = LinearEasing)) }
    val peak = history.maxOfOrNull { maxOf(it.download, it.upload) } ?: 0L
    val animatedPeak by animateFloatAsState(peak.toFloat(), tween(700), label = "peak")
    val label = stringResource(R.string.anfim_traffic_graph)
    Column(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = label }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Legend(down, "↓", last?.download)
            Spacer(Modifier.width(16.dp))
            Legend(up, "↑", last?.upload)
        }
        Spacer(Modifier.height(6.dp))
        Box {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
                listOf(0.34f, 0.67f).forEach { level ->
                    val y = size.height * level
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
                }
                drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                clipRect {
                    val scale = animatedPeak.toLong()
                    trace(HomeLogic.graphLevels(history.map { it.upload }, scale), shift.value, up, 0.10f)
                    trace(HomeLogic.graphLevels(history.map { it.download }, scale), shift.value, down, 0.28f)
                }
            }
        }
    }
}

/** A smooth line with a fading fill under it, anchored to the right edge. */
private fun DrawScope.trace(levels: List<Float>, shift: Float, color: Color, fill: Float) {
    if (levels.isEmpty()) return
    // One point more than fits stays off the left edge, so the line never ends inside the plot.
    val step = size.width / (HomeLogic.SPEED_HISTORY_SIZE - 2)
    val inset = 3.dp.toPx()
    val usable = size.height - inset * 2f
    val points = levels.mapIndexed { index, level ->
        Offset(
            x = size.width - (levels.lastIndex - index) * step + shift * step,
            y = inset + usable * (1f - level),
        )
    }
    val line = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.zipWithNext { from, to ->
            val middle = (from.x + to.x) / 2f
            cubicTo(middle, from.y, middle, to.y, to.x, to.y)
        }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(points.last().x, size.height)
        lineTo(points.first().x, size.height)
        close()
    }
    drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = fill), color.copy(alpha = 0f))))
    drawPath(line, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    val head = Offset(minOf(points.last().x, size.width - inset), points.last().y)
    drawCircle(color.copy(alpha = 0.25f), 5.dp.toPx(), head)
    drawCircle(color, 2.5.dp.toPx(), head)
}

@Composable
private fun Legend(color: Color, arrow: String, bytesPerSecond: Long?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$arrow " + if (bytesPerSecond == null) "—" else "${bytesPerSecond.toTrafficString()}/s",
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            color = subColor(),
            maxLines = 1,
        )
    }
}
