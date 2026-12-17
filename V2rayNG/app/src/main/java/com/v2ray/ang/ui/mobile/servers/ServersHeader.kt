package com.v2ray.ang.ui.mobile.servers

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.RefreshPhase
import com.v2ray.ang.ui.mobile.home.SettleEasing
import com.v2ray.ang.ui.mobile.home.cardColor
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.tintColor
import kotlinx.coroutines.launch

/** What the line under the title says. */
internal sealed interface HeaderStatus {
    data class Idle(val summary: String) : HeaderStatus
    data class Updating(val text: String) : HeaderStatus
    data class Testing(val done: Int, val total: Int) : HeaderStatus
}

/** Title, the counter and the buttons that work on the whole list, with a thin progress line. */
@Composable
internal fun ServersHeader(
    status: HeaderStatus,
    refresh: RefreshPhase?,
    onUpdate: () -> Unit,
    onTest: () -> Unit,
    onStop: () -> Unit,
    onMenu: () -> Unit,
    onAdd: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.anfim_tab_servers),
                    style = TextStyle(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (status) {
                        is HeaderStatus.Idle -> status.summary
                        is HeaderStatus.Updating -> status.text
                        is HeaderStatus.Testing -> stringResource(R.string.anfim_tested_count, status.done, status.total)
                    },
                    style = TextStyle(fontSize = 13.4.sp, lineHeight = 17.sp, fontFeatureSettings = "tnum"),
                    color = subColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(cardColor())
                    .border(BorderStroke(1.dp, lineColor()), CircleShape)
                    .padding(2.dp)
            ) {
                UpdateTool(refresh, onUpdate)
                if (status is HeaderStatus.Testing) {
                    GaugeTool(running = true, onClick = onStop)
                } else {
                    GaugeTool(running = false, onClick = onTest)
                }
                ToolButton(onMenu) {
                    Icon(
                        AnfimIcons.get(AnfimIcons.MORE, 3f),
                        contentDescription = stringResource(R.string.acc_more),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    AnfimIcons.get(AnfimIcons.PLUS, 2.2f),
                    contentDescription = stringResource(R.string.acc_add),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        ProgressLine(status, refresh)
    }
}

@Composable
private fun ProgressLine(status: HeaderStatus, refresh: RefreshPhase?) {
    val progress = remember { Animatable(0f) }
    val testing = status as? HeaderStatus.Testing
    val fraction = testing?.let { if (it.total > 0) it.done.toFloat() / it.total else 0f }
    LaunchedEffect(fraction, refresh) {
        when {
            fraction != null -> progress.animateTo(fraction, tween(350, easing = SettleEasing))
            // The download reports no size, so the line creeps towards the end and waits there.
            refresh == RefreshPhase.LOADING -> {
                progress.snapTo(0f)
                progress.animateTo(0.9f, tween(1500, easing = SettleEasing))
            }

            refresh == RefreshPhase.DONE -> progress.animateTo(1f, tween(250))
            else -> progress.snapTo(0f)
        }
    }
    val visible by animateFloatAsState(
        targetValue = if (fraction != null || refresh != null) 1f else 0f,
        animationSpec = tween(250),
        label = "progress-alpha",
    )
    val color = MaterialTheme.colorScheme.primary
    val track = lineColor()
    Canvas(
        Modifier
            .padding(top = 8.dp, bottom = 9.dp)
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer { alpha = visible }
    ) {
        val radius = CornerRadius(size.height)
        drawRoundRect(track, cornerRadius = radius)
        drawRoundRect(color, size = Size(size.width * progress.value, size.height), cornerRadius = radius)
    }
}

@Composable
private fun ToolButton(onClick: () -> Unit, active: Boolean = false, enabled: Boolean = true, content: @Composable () -> Unit) {
    val well by animateColorAsState(
        targetValue = if (active) tintColor() else tintColor().copy(alpha = 0f),
        animationSpec = tween(250),
        label = "tool-well",
    )
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(well)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Turns while the subscription loads and lands as a check mark once new data is in. */
@Composable
private fun UpdateTool(phase: RefreshPhase?, onClick: () -> Unit) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(phase) {
        if (phase == RefreshPhase.DONE) {
            pop.snapTo(0.3f)
            pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f))
        } else {
            pop.snapTo(1f)
        }
    }
    val angle = if (phase == RefreshPhase.LOADING) {
        val turning = rememberInfiniteTransition(label = "update")
        val value by turning.animateFloat(0f, 360f, infiniteRepeatable(tween(900)), label = "angle")
        value
    } else 0f
    ToolButton(onClick = onClick, active = phase != null, enabled = phase == null) {
        Icon(
            AnfimIcons.get(
                if (phase == RefreshPhase.DONE) AnfimIcons.CHECK else AnfimIcons.REFRESH,
                if (phase == RefreshPhase.DONE) 2.6f else 1.8f,
            ),
            contentDescription = stringResource(R.string.anfim_update_sub),
            tint = if (phase == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = angle
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .size(20.dp),
        )
    }
}

/** A speedometer whose needle swings while servers are being measured; a tap then stops. */
@Composable
private fun GaugeTool(running: Boolean, onClick: () -> Unit) {
    val dial = remember { PathParser().parsePathString("M4.5 18a9 9 0 1 1 15 0").toPath() }
    val angle = if (running) {
        val swing = rememberInfiniteTransition(label = "needle")
        val value by swing.animateFloat(
            initialValue = -95f,
            targetValue = 35f,
            animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "needle-angle",
        )
        value
    } else 0f
    val color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val label = stringResource(if (running) R.string.anfim_stop_test else R.string.anfim_test_sub)
    ToolButton(onClick = onClick, active = running) {
        Canvas(
            Modifier
                .size(20.dp)
                .semantics { contentDescription = label }
        ) {
            // The drawing is on the 24 unit grid of the other icons.
            scale(size.width / 24f, pivot = Offset.Zero) {
                val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(dial, color, style = stroke)
                drawCircle(color, radius = 1f, center = Offset(12f, 14f), style = stroke)
                rotate(angle, pivot = Offset(12f, 14f)) {
                    drawLine(color, Offset(12f, 14f), Offset(16f, 10f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
internal fun ServersSearch(
    query: String,
    placeholder: String = stringResource(R.string.anfim_search_hint),
    onQueryChange: (String) -> Unit,
) {
    // The field keeps its own text: the stored query comes back a frame later.
    var text by remember { mutableStateOf(query) }
    LaunchedEffect(query) { if (query != text) text = query }
    var focused by remember { mutableStateOf(false) }
    val outline by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else lineColor(),
        animationSpec = tween(200),
        label = "search-outline",
    )
    val focus = LocalFocusManager.current
    val textStyle = TextStyle(fontSize = 15.5.sp, color = MaterialTheme.colorScheme.onSurface)
    Row(
        modifier = Modifier
            .padding(bottom = 10.dp)
            .fillMaxWidth()
            .height(48.dp)
            .clip(innerShape())
            .background(cardColor())
            .border(BorderStroke(1.dp, outline), innerShape())
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AnfimIcons.get(AnfimIcons.SEARCH),
            contentDescription = null,
            tint = subColor(),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                onQueryChange(it)
            },
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = placeholder },
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle,
                            color = faintColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            },
        )
        if (text.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        text = ""
                        onQueryChange("")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    AnfimIcons.get(AnfimIcons.CLOSE, 2f),
                    contentDescription = stringResource(R.string.anfim_welcome_clear),
                    tint = subColor(),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** One tab or chip: [key] identifies it, [label] is what it shows. */
internal data class MarkedChoice<K>(val key: K, val label: String, val iconPath: String? = null)

/** Group names with an underline that slides to the picked one. */
@Composable
internal fun <K> GroupTabs(choices: List<MarkedChoice<K>>, selected: K, onSelect: (K) -> Unit) {
    val line = lineColor()
    val accent = MaterialTheme.colorScheme.primary
    MarkedRow(
        choices = choices,
        selected = selected,
        spacing = 20,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val width = 1.dp.toPx()
                drawLine(line, Offset(0f, size.height - width / 2f), Offset(size.width, size.height - width / 2f), width)
            },
        marker = { left, width ->
            val height = 3.dp.toPx()
            drawRoundRect(accent, Offset(left, size.height - height), Size(width, height), CornerRadius(height))
        },
    ) { choice, isSelected ->
        val color by animateColorAsState(
            targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface else subColor(),
            animationSpec = tween(250),
            label = "tab-color",
        )
        Box(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .widthIn(max = 220.dp)
                .clickable(role = Role.Tab) { onSelect(choice.key) }
                .padding(horizontal = 1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = choice.label,
                style = TextStyle(fontSize = 14.4.sp, fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Filter pills; the filled one slides behind the picked filter. */
@Composable
internal fun <K> FilterChips(choices: List<MarkedChoice<K>>, selected: K, onSelect: (K) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val line = lineColor()
    MarkedRow(
        choices = choices,
        selected = selected,
        spacing = 6,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        marker = { left, width ->
            val inset = 4.dp.toPx()
            val height = size.height - inset * 2f
            drawRoundRect(accent, Offset(left, inset), Size(width, height), CornerRadius(height))
        },
    ) { choice, isSelected ->
        val color by animateColorAsState(
            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else subColor(),
            animationSpec = tween(250),
            label = "chip-color",
        )
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Tab) { onSelect(choice.key) }
                .drawBehind {
                    if (!isSelected) {
                        val inset = 4.dp.toPx()
                        val stroke = 1.dp.toPx()
                        val height = size.height - inset * 2f
                        drawRoundRect(
                            color = line,
                            topLeft = Offset(stroke / 2f, inset),
                            size = Size(size.width - stroke, height),
                            cornerRadius = CornerRadius(height),
                            style = Stroke(stroke),
                        )
                    }
                }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (choice.iconPath != null) {
                Icon(
                    AnfimIcons.get(choice.iconPath),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = choice.label,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
            )
        }
    }
}

/** A horizontally scrolling row with a marker that travels to the selected item. */
@Composable
private fun <K> MarkedRow(
    choices: List<MarkedChoice<K>>,
    selected: K,
    spacing: Int,
    modifier: Modifier,
    marker: androidx.compose.ui.graphics.drawscope.DrawScope.(left: Float, width: Float) -> Unit,
    item: @Composable (MarkedChoice<K>, Boolean) -> Unit,
) {
    val scroll = rememberScrollState()
    var viewport by remember { mutableIntStateOf(0) }
    // Left edge and width of every item inside the row.
    val bounds = remember { mutableStateMapOf<K, Pair<Float, Float>>() }
    val target = bounds[selected]
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target == null) {
            width.snapTo(0f)
            return@LaunchedEffect
        }
        val (x, size) = target
        if (width.value == 0f) {
            left.snapTo(x)
            width.snapTo(size)
        } else {
            launch { left.animateTo(x, spring(dampingRatio = 0.72f, stiffness = 380f)) }
            launch { width.animateTo(size, tween(300, easing = SettleEasing)) }
        }
        if (viewport > 0 && (x < scroll.value || x + size > scroll.value + viewport)) {
            scroll.animateScrollTo((x - (viewport - size) / 2f).toInt().coerceAtLeast(0))
        }
    }
    Box(
        modifier
            .onSizeChanged { viewport = it.width }
            .horizontalScroll(scroll)
    ) {
        Row(
            modifier = Modifier.drawBehind { if (width.value > 0f) marker(left.value, width.value) },
            horizontalArrangement = Arrangement.spacedBy(spacing.dp),
        ) {
            choices.forEach { choice ->
                val isSelected = choice.key == selected
                Box(
                    Modifier
                        .onGloballyPositioned { coordinates ->
                            val value = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                            if (bounds[choice.key] != value) bounds[choice.key] = value
                        }
                        .semantics { this.selected = isSelected }
                ) {
                    item(choice, isSelected)
                }
            }
        }
    }
}
