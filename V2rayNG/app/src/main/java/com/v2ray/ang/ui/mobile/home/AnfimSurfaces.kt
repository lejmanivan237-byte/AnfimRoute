package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.v2ray.ang.ui.mobile.appearance.BackdropPhoto
import com.v2ray.ang.ui.mobile.appearance.BackdropStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.v2ray.ang.ui.mobile.compose.LocalAnfimPalette
import com.v2ray.ang.ui.mobile.compose.LocalAppearance

/** Corners follow the radius chosen on the appearance page; inner blocks are a little tighter. */
@Composable
internal fun cardShape(): RoundedCornerShape = RoundedCornerShape(LocalAppearance.current.radius.dp)

@Composable
internal fun innerShape(): RoundedCornerShape = RoundedCornerShape((LocalAppearance.current.radius * 0.62f).dp)

/** The card tone of the design: a little lighter than the page and almost opaque. */
@Composable
internal fun cardColor(): Color = LocalAnfimPalette.current.card

@Composable
internal fun Modifier.anfimCard(): Modifier {
    val shape = cardShape()
    return clip(shape)
        .background(cardColor())
        .border(BorderStroke(1.dp, lineColor()), shape)
}

/**
 * One slice of a card whose rows are separate items of a lazy list. Only the first slice has the
 * upper corners and only the last one the lower; between them just the sides are outlined.
 */
@Composable
internal fun Modifier.anfimCardSlice(first: Boolean, last: Boolean): Modifier =
    anfimCardSlice(first = first, closed = { if (last) 1f else 0f })

/**
 * The same slice, with its lower corners shown by [closed]: 0 hides them, 1 rounds them, and
 * anything between rounds them part of the way, so a card can close up smoothly.
 */
@Composable
internal fun Modifier.anfimCardSlice(first: Boolean, closed: () -> Float): Modifier {
    val fill = cardColor()
    val line = lineColor()
    val cornerRadius = LocalAppearance.current.radius
    return drawBehind {
        val radius = cornerRadius.dp.toPx()
        val stroke = 1.dp.toPx()
        // The corners a slice must not show are drawn outside it and cut off.
        val top = if (first) 0f else -radius * 2f
        val bottom = size.height + radius * 2f * (1f - closed().coerceIn(0f, 1f))
        clipRect {
            drawRoundRect(fill, Offset(0f, top), Size(size.width, bottom - top), CornerRadius(radius))
            drawRoundRect(
                color = line,
                topLeft = Offset(stroke / 2f, top + stroke / 2f),
                size = Size(size.width - stroke, bottom - top - stroke),
                cornerRadius = CornerRadius(radius),
                style = Stroke(stroke),
            )
        }
    }
}

@Composable
internal fun wellColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.065f)

@Composable
internal fun lineColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)

/** Secondary text. */
@Composable
internal fun subColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)

/** Decorations such as chevrons and idle dots. */
@Composable
internal fun faintColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)

/** Background and outline of the selected row. */
@Composable
internal fun tintColor(): Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)

@Composable
internal fun edgeColor(): Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)

/** Green, amber or red by latency; the thresholds match a request through the server. */
@Composable
internal fun delayColor(delayMillis: Long): Color {
    val palette = LocalAnfimPalette.current
    if (LocalAppearance.current.monoPing) {
        // Black and white ping: only the strength of the ink tells fast from slow.
        return when {
            delayMillis < 0L || delayMillis > HomeLogic.SLOW_DELAY_MILLIS -> palette.text.copy(alpha = 0.3f)
            delayMillis > HomeLogic.FAIR_DELAY_MILLIS -> palette.text.copy(alpha = 0.6f)
            else -> palette.text
        }
    }
    return when {
        delayMillis < 0L || delayMillis > HomeLogic.SLOW_DELAY_MILLIS -> palette.bad
        delayMillis > HomeLogic.FAIR_DELAY_MILLIS -> palette.fair
        else -> palette.good
    }
}

private val ROUTE_LINES = listOf(
    "M-20 140C90 150 70 270 190 285S330 200 430 230",
    "M-20 168C80 180 62 298 188 314S335 232 430 262",
    "M-20 196C70 212 54 326 186 343S340 264 430 294",
    "M-20 560C110 520 150 640 260 610S360 480 430 490",
    "M-20 590C112 550 152 672 266 640S365 512 430 522",
)

/** The page background: route lines or glow, a plain colour, or the chosen photo. */
@Composable
internal fun AnfimBackground(
    connected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val appearance = LocalAppearance.current
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, appearance.backdrop, appearance.photoVersion) {
        value = if (appearance.backdrop == BackdropStyle.PHOTO) {
            withContext(Dispatchers.IO) { BackdropPhoto.load(context)?.asImageBitmap() }
        } else null
    }
    val first by animateFloatAsState(if (connected) 0.22f else 0.09f, tween(800), label = "glow")
    val second by animateFloatAsState(if (connected) 0.13f else 0.06f, tween(800), label = "glow2")
    val lines = remember { ROUTE_LINES.map { PathParser().parsePathString(it).toPath() } }
    val showLines = appearance.backdrop == BackdropStyle.LINES
    val showGlow = appearance.backdrop == BackdropStyle.LINES || appearance.backdrop == BackdropStyle.GLOW
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        photo?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // Blur needs Android 12; older versions show the photo sharp.
                modifier = Modifier
                    .fillMaxSize()
                    .blur(appearance.backdropBlur.dp),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.7f))))
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    fun glow(center: Offset, alpha: Float) {
                        val radius = 260.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to accent.copy(alpha = alpha),
                                0.45f to accent.copy(alpha = alpha * 0.6f),
                                1f to accent.copy(alpha = 0f),
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                            center = center,
                        )
                    }
                    if (showGlow) {
                        glow(Offset(30.dp.toPx(), 180.dp.toPx()), first)
                        glow(Offset(size.width + 10.dp.toPx(), 490.dp.toPx()), second)
                    }
                    if (showLines) {
                        // The lines are drawn on a 400 x 860 grid that covers the screen and stays centred.
                        val factor = maxOf(size.width / 400f, size.height / 860f)
                        translate((size.width - 400f * factor) / 2f, (size.height - 860f * factor) / 2f) {
                            scale(factor, pivot = Offset.Zero) {
                                val line = Stroke(width = 1.dp.toPx() / factor)
                                lines.forEach { drawPath(it, ink.copy(alpha = 0.085f), style = line) }
                            }
                        }
                    }
                },
            content = content,
        )
    }
}
