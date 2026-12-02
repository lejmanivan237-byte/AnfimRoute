package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.extension.delay
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.util.Utils

private const val INTRO_MILLIS = 1750

/**
 * Asks for a subscription link. Shown while there are no servers, and on request from the
 * settings tab ([firstLaunch] false). The text is not saved to instance state: it is a secret.
 */
@Composable
internal fun WelcomeScreen(
    state: WelcomeState,
    firstLaunch: Boolean,
    onAction: (MainAction) -> Unit,
    onClose: () -> Unit,
    onCancel: () -> Unit,
    onEdited: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var link by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<Int?>(null) }
    val loading = state is WelcomeState.Loading
    val done = state as? WelcomeState.Done

    LaunchedEffect(done) {
        if (done != null) {
            delay(1500)
            onDone()
        }
    }

    val failure = (state as? WelcomeState.Failed)?.let {
        when (it.reason) {
            ImportFailure.NO_SERVERS_RECEIVED -> R.string.anfim_err_no_answer
            ImportFailure.NOTHING_FOUND -> R.string.anfim_err_nothing
            ImportFailure.ALREADY_ADDED -> R.string.anfim_err_exists
        }
    }
    val errorRes = problem ?: failure

    fun clearError() {
        problem = null
        if (state is WelcomeState.Failed) onEdited()
    }

    fun submit() {
        val found = HomeLogic.linkProblem(link)
        if (found == null) {
            problem = null
            focusManager.clearFocus()
            onAction(MainAction.WelcomeImport(link))
        } else {
            problem = when (found) {
                LinkProblem.EMPTY -> R.string.anfim_err_empty
                LinkProblem.UNENCRYPTED -> R.string.anfim_err_http
                LinkProblem.NOT_A_LINK -> R.string.anfim_err_not_link
            }
        }
    }

    fun paste() {
        // Utils.getClipboard returns the word "null" for an empty clipboard.
        val text = Utils.getClipboard(context).trim()
        if (text.isEmpty() || text == "null") {
            problem = R.string.anfim_err_empty_clipboard
        } else {
            clearError()
            link = text
        }
    }

    AnfimBackground(
        connected = done != null,
        // A tap beside the field hides the keyboard without adding a control for screen readers.
        modifier = Modifier.pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val markSize = (maxHeight * 0.22f).coerceIn(112.dp, 168.dp)
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RouteMark(loading = loading, done = done != null, modifier = Modifier.size(markSize))
                    Spacer(Modifier.height(34.dp))
                    Text(
                        text = stringResource(if (done != null) R.string.anfim_welcome_done else R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    AnimatedContent(
                        targetState = state,
                        transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(120)) },
                        contentKey = { it::class },
                        label = "subtitle",
                    ) { current ->
                        Text(
                            text = when (current) {
                                WelcomeState.Loading -> stringResource(R.string.anfim_welcome_loading)
                                is WelcomeState.Done -> stringResource(R.string.anfim_welcome_found, current.serverCount)
                                else -> stringResource(R.string.anfim_welcome_prompt)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (loading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .width(220.dp),
                        )
                    }
                }

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (loading) {
                        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    } else if (done == null) {
                        OutlinedTextField(
                            value = link,
                            onValueChange = {
                                link = it
                                clearError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.anfim_link_field)) },
                            placeholder = { Text("https://") },
                            isError = errorRes != null,
                            maxLines = 3,
                            shape = innerShape(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                                autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            trailingIcon = if (link.isEmpty()) null else {
                                {
                                    IconButton(onClick = {
                                        link = ""
                                        clearError()
                                    }) {
                                        Icon(
                                            painterResource(R.drawable.ic_close_24dp),
                                            contentDescription = stringResource(R.string.anfim_welcome_clear),
                                        )
                                    }
                                }
                            },
                        )
                        if (errorRes != null) {
                            Text(
                                text = stringResource(errorRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        Button(
                            onClick = { if (link.isBlank()) paste() else submit() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = innerShape(),
                        ) {
                            Text(
                                stringResource(
                                    if (link.isBlank()) R.string.anfim_welcome_paste else R.string.anfim_welcome_add
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SourceButton(R.drawable.ic_scan_24dp, R.string.anfim_welcome_qr, Modifier.weight(1f)) {
                                clearError()
                                onAction(MainAction.WelcomeScanQRcode)
                            }
                            SourceButton(R.drawable.ic_file_24dp, R.string.anfim_welcome_file, Modifier.weight(1f)) {
                                clearError()
                                onAction(MainAction.WelcomePickFile)
                            }
                        }
                        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(
                                    if (firstLaunch) R.string.anfim_welcome_skip else R.string.anfim_welcome_close
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceButton(iconRes: Int, labelRes: Int, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = innerShape(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(labelRes), color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The app mark: it assembles itself on entry, its ring runs while loading and rings spread from it
 * when the servers arrive. Coordinates follow the launcher icon geometry.
 */
@Composable
private fun RouteMark(loading: Boolean, done: Boolean, modifier: Modifier = Modifier) {
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    val intro = remember { Animatable(if (introPlayed) 1f else 0f) }
    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(INTRO_MILLIS, easing = LinearEasing))
        introPlayed = true
    }
    val spread = remember { Animatable(1f) }
    LaunchedEffect(done) {
        if (done) {
            spread.snapTo(0f)
            spread.animateTo(1f, tween(1250, easing = LinearEasing))
        }
    }
    var comet = 0f
    if (loading) {
        val transition = rememberInfiniteTransition(label = "loading")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing)),
            label = "comet",
        )
        comet = value
    }
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface

    Canvas(modifier) {
        val unit = size.minDimension / 780f
        // The mark is centred on (627.5, 594) in icon coordinates.
        fun point(x: Float, y: Float) = Offset(center.x + (x - 627.5f) * unit, center.y + (y - 594f) * unit)
        fun phase(fromMillis: Int, toMillis: Int) =
            ((intro.value * INTRO_MILLIS - fromMillis) / (toMillis - fromMillis)).coerceIn(0f, 1f)

        val halo = size.minDimension * 0.58f
        drawCircle(ink.copy(alpha = if (done) 0.14f else 0.065f), halo)
        drawCircle(ink.copy(alpha = if (done) 0.4f else 0.09f), halo, style = Stroke(1.dp.toPx()))
        if (spread.value < 1f) {
            for (shift in listOf(0f, 0.1f)) {
                val t = ((spread.value - shift) / 0.9f).coerceIn(0f, 1f)
                drawCircle(accent.copy(alpha = 0.6f * (1f - t)), halo * (1f + 0.6f * t), style = Stroke(1.5.dp.toPx()))
            }
        }

        val ring = point(627.5f, 624f)
        val radius = 210f * unit
        val arcOffset = Offset(ring.x - radius, ring.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val ringStroke = Stroke(87f * unit, cap = StrokeCap.Round)
        drawArc(ink.copy(alpha = 0.09f), 305f, 290f, false, arcOffset, arcSize, style = ringStroke)
        if (loading) {
            val sweep = 40f + 140f * (1f - kotlin.math.abs(2f * comet - 1f))
            val start = 305f + (290f - sweep) * comet
            drawArc(accent, start, sweep, false, arcOffset, arcSize, style = ringStroke)
        } else {
            val drawn = phase(150, 1200)
            if (drawn > 0f) drawArc(accent, 305f, 290f * drawn, false, arcOffset, arcSize, style = ringStroke)
        }

        val dim = if (loading) 0.3f + 0.7f * kotlin.math.abs(2f * comet - 1f) else 1f
        val stem = phase(950, 1350)
        if (stem > 0f) {
            val bottom = point(627.5f, 690f)
            val top = point(627.5f, 690f - (690f - 364.5f) * stem)
            drawLine(accent.copy(alpha = dim), bottom, top, strokeWidth = 40f * unit, cap = StrokeCap.Round)
        }
        drawCircle(accent.copy(alpha = dim), 32.5f * unit * phase(800, 1250), point(627.5f, 690f))
        drawCircle(accent.copy(alpha = dim), 53.5f * unit * phase(1250, 1750), point(627.5f, 364.5f))
    }
}
