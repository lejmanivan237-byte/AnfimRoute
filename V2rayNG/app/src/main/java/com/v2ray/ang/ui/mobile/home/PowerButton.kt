package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class PowerPhase { DISCONNECTED, CONNECTING, CONNECTED }

private const val BURST_MILLIS = 1370
private const val EBB_MILLIS = 720

/**
 * The round connect button. Rings gather and a comet circles it while connecting; on success the
 * accent fills it from the centre and rings burst outwards; on disconnect they fall back in.
 */
@Composable
internal fun PowerButton(
    phase: PowerPhase,
    diameter: Dp,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connected = phase == PowerPhase.CONNECTED
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val fill by animateFloatAsState(
        targetValue = if (connected) 1f else 0f,
        animationSpec = tween(if (connected) 700 else 500, easing = CubicBezierEasing(0.6f, 0f, 0.25f, 1f)),
        label = "fill",
    )
    val closedRing by animateFloatAsState(
        targetValue = if (connected) 360f else 0f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "ring",
    )
    // 1 means the one-shot animation has finished.
    val burst = remember { Animatable(1f) }
    val ebb = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(phase) }
    LaunchedEffect(phase) {
        val from = previous
        previous = phase
        if (connected && from != PowerPhase.CONNECTED) {
            ebb.snapTo(1f)
            burst.snapTo(0f)
            burst.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
        } else if (!connected && from == PowerPhase.CONNECTED) {
            burst.snapTo(1f)
            ebb.snapTo(0f)
            ebb.animateTo(1f, tween(EBB_MILLIS, easing = LinearEasing))
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.945f else 1f, tween(180), label = "press")

    Box(modifier = modifier.size(diameter + 54.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val radius = size.minDimension / 2f
            val inner = radius + 13.dp.toPx()
            if (fill > 0f) {
                // Light spilling past the button once it is on.
                val reach = radius + 54.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to accent.copy(alpha = 0.45f * fill),
                        radius / reach to accent.copy(alpha = 0.34f * fill),
                        1f to accent.copy(alpha = 0f),
                        center = center,
                        radius = reach,
                    ),
                    radius = reach,
                )
            }
            drawCircle(if (connected) accent.copy(alpha = 0.15f) else ink.copy(alpha = 0.065f), inner)
            drawCircle(
                if (connected) accent.copy(alpha = 0.42f) else ink.copy(alpha = 0.09f),
                inner,
                style = Stroke(1.dp.toPx()),
            )
            if (!connected) {
                drawCircle(ink.copy(alpha = 0.06f), radius + 27.dp.toPx(), style = Stroke(1.dp.toPx()))
            }
            if (closedRing > 0f) {
                drawRingArc(accent.copy(alpha = 0.95f), inner, -90f, closedRing, 2.4.dp)
            }
            drawBurst(accent, radius, burst.value)
            drawEbb(accent, radius, ebb.value)
        }
        if (connected) BreathingRing(diameter, accent)
        if (phase == PowerPhase.CONNECTING) ConnectingRings(diameter, accent)

        val pulse = if (phase == PowerPhase.CONNECTING) chargingPulse() else 1f
        Box(
            modifier = Modifier
                .size(diameter)
                .graphicsLayer {
                    val scale = pressScale * thumpScale(burst.value) * sinkScale(ebb.value)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .drawBehind {
                    drawCircle(ink.copy(alpha = 0.075f))
                    // Glass: a highlight from the top and a faint reflection along the bottom edge.
                    drawCircle(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.14f),
                            0.46f to Color.White.copy(alpha = 0f),
                        )
                    )
                    drawCircle(
                        Brush.verticalGradient(
                            0.78f to ink.copy(alpha = 0f),
                            1f to ink.copy(alpha = 0.1f),
                        )
                    )
                    if (fill > 0f) drawCircle(accent, size.minDimension / 2f * fill * 1.02f)
                }
                .border(1.dp, ink.copy(alpha = 0.12f * (1f - fill)), CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AnfimIcons.get(AnfimIcons.POWER, 1.7f),
                contentDescription = contentDescription,
                tint = lerp(ink, MaterialTheme.colorScheme.onPrimary, fill),
                modifier = Modifier
                    .size(diameter * 0.32f)
                    .graphicsLayer {
                        val scale = 0.84f + 0.16f * pulse
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.5f + 0.5f * pulse
                    },
            )
        }
    }
}

@Composable
private fun chargingPulse(): Float {
    val transition = rememberInfiniteTransition(label = "charge")
    val value by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(625), RepeatMode.Reverse),
        label = "pulse",
    )
    return value
}

@Composable
private fun BreathingRing(diameter: Dp, accent: Color) {
    val transition = rememberInfiniteTransition(label = "breathe")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "breath",
    )
    Canvas(Modifier.size(diameter)) {
        val radius = (size.minDimension / 2f + 27.dp.toPx()) * (1f + 0.045f * value)
        drawCircle(accent.copy(alpha = 0.27f * (1f - 0.7f * value)), radius, style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun ConnectingRings(diameter: Dp, accent: Color) {
    val transition = rememberInfiniteTransition(label = "connecting")
    val gather by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1650, easing = LinearEasing)),
        label = "gather",
    )
    val comet by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing)),
        label = "comet",
    )
    Canvas(Modifier.size(diameter)) {
        val radius = size.minDimension / 2f
        for (index in 0..2) {
            val t = (gather + index / 3f) % 1f
            val alpha = 0.32f * if (t < 0.45f) t / 0.45f else (1f - t) / 0.55f
            drawCircle(accent.copy(alpha = alpha), radius * (1.46f - 0.44f * t), style = Stroke(1.5.dp.toPx()))
        }
        val sweep = 22f + 115f * (1f - kotlin.math.abs(2f * comet - 1f))
        drawRingArc(accent, radius + 13.dp.toPx(), -90f + 360f * comet, sweep)
    }
}

private fun DrawScope.drawRingArc(color: Color, radius: Float, start: Float, sweep: Float, width: Dp = 2.4.dp) {
    drawArc(
        color = color,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width.toPx(), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawBurst(accent: Color, radius: Float, progress: Float) {
    if (progress >= 1f) return
    for (delayMillis in listOf(0, 100, 220)) {
        val t = (progress * BURST_MILLIS - delayMillis) / 1150f
        if (t <= 0f || t >= 1f) continue
        val eased = 1f - (1f - t) * (1f - t) * (1f - t)
        drawCircle(accent.copy(alpha = 0.75f * (1f - t)), radius * (1f + 0.8f * eased), style = Stroke(1.5.dp.toPx()))
    }
}

private fun DrawScope.drawEbb(accent: Color, radius: Float, progress: Float) {
    if (progress >= 1f) return
    for (delayMillis in listOf(0, 100)) {
        val t = (progress * EBB_MILLIS - delayMillis) / 620f
        if (t <= 0f || t >= 1f) continue
        val alpha = 0.45f * if (t < 0.35f) t / 0.35f else (1f - t) / 0.65f
        drawCircle(accent.copy(alpha = alpha), radius * (1.5f - 0.62f * t), style = Stroke(1.5.dp.toPx()))
    }
}

private fun thumpScale(progress: Float): Float {
    val t = progress * BURST_MILLIS / 750f
    return when {
        progress >= 1f || t >= 1f -> 1f
        t < 0.28f -> 1f + 0.075f * (t / 0.28f)
        t < 0.55f -> 1.075f - 0.1f * ((t - 0.28f) / 0.27f)
        t < 0.78f -> 0.975f + 0.037f * ((t - 0.55f) / 0.23f)
        else -> 1.012f - 0.012f * ((t - 0.78f) / 0.22f)
    }
}

private fun sinkScale(progress: Float): Float =
    if (progress >= 1f) 1f else 1f - 0.06f * (1f - kotlin.math.abs(2f * progress - 1f))
