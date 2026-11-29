package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme

internal val CardShape = RoundedCornerShape(24.dp)
internal val InnerShape = RoundedCornerShape(15.dp)

/** Translucent in the dark theme, solid white in the light one. */
@Composable
internal fun Modifier.anfimCard(): Modifier {
    val ink = MaterialTheme.colorScheme.onSurface
    val fill = if (LocalDarkTheme.current) ink.copy(alpha = 0.065f)
    else MaterialTheme.colorScheme.surfaceContainerLowest
    return clip(CardShape)
        .background(fill)
        .border(BorderStroke(1.dp, ink.copy(alpha = 0.09f)), CardShape)
}

@Composable
internal fun wellColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.065f)

/** Green, amber or red by latency; the thresholds match a request through the server. */
@Composable
internal fun delayColor(delayMillis: Long): Color {
    val dark = LocalDarkTheme.current
    return when {
        delayMillis < 0L || delayMillis > 450L -> MaterialTheme.colorScheme.error
        delayMillis > 250L -> if (dark) Color(0xFFFFD60A) else Color(0xFFB27700)
        else -> MaterialTheme.colorScheme.tertiary
    }
}

/** The page background: thin route lines and a soft glow that brightens while connected. */
@Composable
internal fun AnfimBackground(
    connected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val glow by animateFloatAsState(if (connected) 0.2f else 0.09f, tween(800), label = "glow")
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                val center = Offset(size.width * 0.08f, size.height * 0.2f)
                val radius = size.width * 0.75f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = glow), Color.Transparent), center, radius
                    ),
                    radius = radius,
                    center = center,
                )
                val x = size.width / 400f
                val y = size.height / 860f
                val line = Stroke(width = 1.dp.toPx())
                for (shift in 0..2) {
                    val d = shift * 28f
                    val path = Path().apply {
                        moveTo(-20f * x, (140f + d) * y)
                        cubicTo(90f * x, (150f + d) * y, 70f * x, (270f + d) * y, 190f * x, (285f + d) * y)
                        cubicTo(310f * x, (300f + d) * y, 330f * x, (200f + d) * y, 430f * x, (230f + d) * y)
                    }
                    drawPath(path, ink.copy(alpha = 0.075f), style = line)
                }
                for (shift in 0..1) {
                    val d = shift * 30f
                    val path = Path().apply {
                        moveTo(-20f * x, (560f + d) * y)
                        cubicTo(110f * x, (520f + d) * y, 150f * x, (640f + d) * y, 260f * x, (610f + d) * y)
                        cubicTo(370f * x, (580f + d) * y, 360f * x, (480f + d) * y, 430f * x, (490f + d) * y)
                    }
                    drawPath(path, ink.copy(alpha = 0.075f), style = line)
                }
            },
        content = content,
    )
}
