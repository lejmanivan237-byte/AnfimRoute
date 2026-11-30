package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R

/**
 * The "check connection" cell: a heartbeat line runs while the request is out, then the measured
 * delay pops in with a ring spreading from it. The cell stays a button for the next check.
 */
@Composable
internal fun RowScope.CheckCell(check: ConnectionCheck?, onTest: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val success = MaterialTheme.colorScheme.tertiary
    val failure = MaterialTheme.colorScheme.error
    val ring = remember { Animatable(1f) }
    var ringColor by remember { mutableStateOf(Color.Transparent) }
    LaunchedEffect(check) {
        if (check !is ConnectionCheck.Done) {
            ring.snapTo(1f)
            return@LaunchedEffect
        }
        ringColor = if (check.delayMillis >= 0L) success else failure
        ring.snapTo(0f)
        ring.animateTo(1f, tween(750))
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = 54.dp)
            .clickable(enabled = check != ConnectionCheck.Running, role = Role.Button, onClick = onTest)
            .drawBehind {
                val progress = ring.value
                if (progress < 1f) {
                    drawCircle(
                        color = ringColor.copy(alpha = 0.45f * (1f - progress)),
                        radius = size.maxDimension * (0.1f + 0.7f * progress),
                    )
                }
            }
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = check,
            transitionSpec = {
                val entering = if (targetState is ConnectionCheck.Done) {
                    scaleIn(spring(dampingRatio = 0.5f, stiffness = 380f), initialScale = 0.4f) + fadeIn(tween(180))
                } else {
                    slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(260))
                }
                entering togetherWith fadeOut(tween(120))
            },
            contentAlignment = Alignment.Center,
            label = "check",
        ) { current ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (current) {
                    null -> {
                        Heartbeat(accent, running = false)
                        Caption(stringResource(R.string.anfim_check_connection), accent)
                    }

                    ConnectionCheck.Running -> {
                        Heartbeat(accent, running = true)
                        Caption(stringResource(R.string.anfim_checking), accent)
                    }

                    is ConnectionCheck.Done -> {
                        val ok = current.delayMillis >= 0L
                        Text(
                            text = if (ok) stringResource(R.string.server_test_delay_value, current.delayMillis) else "✕",
                            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = if (ok) success else failure,
                            maxLines = 1,
                        )
                        Caption(
                            stringResource(if (ok) R.string.anfim_check_ok else R.string.anfim_check_failed),
                            subColor(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Caption(text: String, color: Color) {
    Text(
        text = text,
        style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A pulse line; while [running] a bright stretch travels along it again and again. */
@Composable
private fun Heartbeat(color: Color, running: Boolean) {
    val travel = if (running) {
        val beat = rememberInfiniteTransition(label = "heartbeat")
        val value by beat.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "travel")
        value
    } else null
    Canvas(
        Modifier
            .padding(bottom = 3.dp)
            .size(width = if (running) 52.dp else 24.dp, height = 19.dp)
    ) {
        val points = listOf(0f to 0.55f, 0.24f to 0.55f, 0.38f to 0.1f, 0.56f to 0.92f, 0.7f to 0.4f, 0.8f to 0.55f, 1f to 0.55f)
        val path = Path().apply {
            points.forEachIndexed { index, (x, y) ->
                if (index == 0) moveTo(x * size.width, y * size.height) else lineTo(x * size.width, y * size.height)
            }
        }
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (travel == null) {
            drawPath(path, color, style = stroke)
        } else {
            drawPath(path, color.copy(alpha = 0.2f), style = stroke)
            val measure = PathMeasure().apply { setPath(path, false) }
            val length = measure.length
            // The stretch enters from the left end and leaves past the right one.
            val head = travel * length * 1.45f
            val part = Path()
            measure.getSegment((head - length * 0.45f).coerceAtLeast(0f), head.coerceAtMost(length), part, true)
            drawPath(part, color, style = stroke)
        }
    }
}
