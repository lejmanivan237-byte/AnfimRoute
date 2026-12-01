package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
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
