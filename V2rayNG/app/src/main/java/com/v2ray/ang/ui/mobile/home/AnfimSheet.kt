package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import kotlinx.coroutines.launch

/** The easing of the design: quick to start, long to settle. */
internal val SettleEasing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)

private val SHEET_SHAPE = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

/** One row of a sheet. Destructive rows are drawn in red, in a group of their own. */
internal data class SheetItem(
    val iconPath: String,
    val label: String,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * A panel that rises from the bottom edge. [content] receives `close`, which plays the exit
 * animation, dismisses the sheet and only then runs what was picked.
 */
@Composable
internal fun AnfimSheet(
    title: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    val dismissDistance = with(LocalDensity.current) { 90.dp.toPx() }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(340, easing = SettleEasing)) }
    val close: (() -> Unit) -> Unit = { then ->
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(220))
                latestDismiss()
                then()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (onBack != null) onBack() else close {} },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The scrim below fades with the sheet, so the window must not add its own.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black.copy(alpha = 0.5f * progress.value)) }
                    .pointerInput(Unit) { detectTapGestures { close {} } }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .padding(top = 40.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                val background = MaterialTheme.colorScheme.background
                val surface = if (LocalDarkTheme.current) lerp(background, Color.White, 0.065f) else background
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .graphicsLayer { translationY = (1f - progress.value) * size.height + drag }
                        .clip(SHEET_SHAPE)
                        .background(surface)
                        .border(BorderStroke(1.dp, lineColor()), SHEET_SHAPE)
                        // Taps on the panel itself must not reach the scrim.
                        .pointerInput(Unit) { detectTapGestures {} }
                        .semantics { paneTitle = title }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                state = rememberDraggableState { delta -> drag = (drag + delta).coerceAtLeast(0f) },
                                orientation = Orientation.Vertical,
                                onDragStopped = {
                                    if (drag > dismissDistance) close {} else drag = 0f
                                    Unit
                                },
                            )
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(width = 36.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(faintColor())
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = TextStyle(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 2.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            val closeLabel = stringResource(R.string.anfim_welcome_close)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClickLabel = closeLabel, role = Role.Button) { close {} },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(wellColor()),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        AnfimIcons.get(AnfimIcons.CLOSE, 2.4f),
                                        contentDescription = closeLabel,
                                        tint = subColor(),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp),
                    ) {
                        content(close)
                    }
                }
            }
        }
    }
}

/** A rounded block of rows, each with an icon tile. */
@Composable
internal fun SheetGroup(items: List<SheetItem>, onPick: (SheetItem) -> Unit) {
    if (items.isEmpty()) return
    Column(
        Modifier
            .padding(bottom = 10.dp)
            .fillMaxWidth()
            .clip(cardShape())
            .background(wellColor())
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                Box(
                    Modifier
                        .padding(start = 60.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(lineColor())
                )
            }
            val accent = if (item.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onPick(item) }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AnfimIcons.get(item.iconPath),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = item.label,
                    style = TextStyle(fontSize = 16.sp, lineHeight = 20.sp),
                    color = if (item.danger) accent else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
