package com.v2ray.ang.ui.mobile.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.extension.delay
import com.v2ray.ang.handler.AppNotificationData
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.AppNotificationType

val LocalAppNotification = staticCompositionLocalOf<AppNotificationManager> {
    AppNotificationManager
}

private const val MaxNotificationQueueSize = 8
private const val InterNotificationDelayMs = 250L

private enum class InternalNotificationPosition {
    BOTTOM, TOP, CENTER
}

// Single internal variable to control global popup position (BOTTOM, TOP, or CENTER)
private val GlobalNotificationPosition = InternalNotificationPosition.BOTTOM

@Composable
fun AppNotificationBridge() {
    val lifecycleOwner = LocalLifecycleOwner.current
    val queue = remember { mutableStateListOf<AppNotificationData>() }
    var currentData by remember { mutableStateOf<AppNotificationData?>(null) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            AppNotificationManager.notifications.collect { data ->
                if (queue.size >= MaxNotificationQueueSize) {
                    queue.removeAt(0)
                }
                queue.add(data)
            }
        }
    }

    LaunchedEffect(queue.size, currentData) {
        if (currentData == null && queue.isNotEmpty()) {
            val nextData = queue.removeAt(0)
            currentData = nextData
        }
    }

    LaunchedEffect(currentData) {
        if (currentData != null) {
            delay(currentData!!.durationMs)
            currentData = null
            delay(InterNotificationDelayMs)
        }
    }

    AppNotificationHost(
        data = currentData,
        onDismiss = { currentData = null }
    )
}

// Above the floating bar of the main screen.
private val NotificationBottomOffset = 96.dp

// What each kind of message is told by.
private val NotificationGreen = Color(0xFF4ADE80)
private val NotificationRed = Color(0xFFFF6B6B)
private val NotificationBlue = Color(0xFF7AA2FF)

/** The message that has just been shown, kept so that it can be seen leaving. */
private class LastNotification {
    var data: AppNotificationData? = null
}

@Composable
fun AppNotificationHost(
    data: AppNotificationData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val last = remember { LastNotification() }
    if (data != null) last.data = data
    val shown = data ?: last.data

    BoxWithConstraints(modifier = modifier.fillMaxSize().zIndex(999f)) {
        val maxCardHeight = maxHeight * 0.5f
        val navigationBarHeight = with(LocalDensity.current) {
            WindowInsets.navigationBars.getBottom(this).toDp()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = NotificationBottomOffset + navigationBarHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = data != null,
                enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 340f)) { it / 2 } +
                        fadeIn(tween(200)) +
                        scaleIn(spring(dampingRatio = 0.8f, stiffness = 340f), initialScale = 0.9f),
                exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeOut(tween(200)) +
                        scaleOut(tween(240), targetScale = 0.94f)
            ) {
                if (shown != null) {
                    NotificationCard(shown, maxCardHeight, onDismiss)
                }
            }
        }
    }
}

/**
 * A card in the look of the rest of the app: a tile in the color of the message, the text, and
 * a thin line that runs out as the message goes. A tap or a downward swipe sends it away.
 */
@Composable
private fun NotificationCard(
    data: AppNotificationData,
    maxHeight: Dp,
    onDismiss: () -> Unit,
) {
    val accent = when (data.type) {
        AppNotificationType.SUCCESS -> NotificationGreen
        AppNotificationType.ERROR -> NotificationRed
        AppNotificationType.INFO -> NotificationBlue
        AppNotificationType.NORMAL -> MaterialTheme.colorScheme.onSurface
    }
    val iconPath = when (data.type) {
        AppNotificationType.SUCCESS -> AnfimIcons.CHECK
        AppNotificationType.ERROR -> AnfimIcons.WARNING
        else -> AnfimIcons.INFO
    }
    val shape = RoundedCornerShape(22.dp)
    val remaining = remember(data) { Animatable(1f) }
    val dragOffset = remember(data) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(data) {
        remaining.animateTo(0f, tween(data.durationMs.toInt(), easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 420.dp)
            .graphicsLayer { translationY = dragOffset.value }
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, lineColor(), shape)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    scope.launch { dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(-24f)) }
                },
                onDragStopped = { velocity ->
                    if (dragOffset.value > 70f || velocity > 1500f) {
                        onDismiss()
                    } else {
                        dragOffset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f))
                    }
                },
            )
            .clickable { onDismiss() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AnfimIcons.get(iconPath),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = data.message.toString(),
                    style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AnfimIcons.get(AnfimIcons.CLOSE),
                    contentDescription = null,
                    tint = subColor(),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, end = 18.dp, bottom = 6.dp)
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(remaining.value)
                    .fillMaxHeight()
                    .background(accent.copy(alpha = 0.7f))
            )
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val iconColor = Color.White.copy(alpha = 0.8f)
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val w = size.width
            val h = size.height
            val stroke = 1.8.dp.toPx()
            drawLine(
                color = iconColor,
                start = Offset(0f, 0f),
                end = Offset(w, h),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = iconColor,
                start = Offset(w, 0f),
                end = Offset(0f, h),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}
