package com.v2ray.ang.ui.mobile

import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.handler.AppEntry
import com.v2ray.ang.handler.UpdateNotice
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.wellColor
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.util.Utils
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

/** Shows the update window on each return to the app, until the new version is installed. */
@Composable
internal fun UpdateNoticeHost() {
    val entry by AppEntry.count.collectAsStateWithLifecycle()
    val closed by AppEntry.noticeClosed.collectAsStateWithLifecycle()
    var notice by remember { mutableStateOf<CheckUpdateResult?>(null) }
    LaunchedEffect(entry) { notice = UpdateNotice.pending() }

    val context = LocalContext.current
    val update = notice ?: return
    if (closed == entry) return
    UpdateDialog(
        update = update,
        onDownload = {
            AppEntry.noticeClosed.value = entry
            update.downloadUrl?.let { Utils.openUri(context, it) }
        },
        onClose = { AppEntry.noticeClosed.value = entry },
    )
}

@Composable
internal fun UpdateDialog(update: CheckUpdateResult, onDownload: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
        val glow = rememberInfiniteTransition(label = "glow").animateFloat(
            initialValue = 0.10f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1800), RepeatMode.Reverse),
            label = "alpha",
        )
        val shape = RoundedCornerShape(30.dp)
        val accent = MaterialTheme.colorScheme.primary
        val notes = plainNotes(update.releaseNotes.orEmpty())

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 0.86f + 0.14f * appear.value
                    scaleX = scale
                    scaleY = scale
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(MaterialTheme.colorScheme.background)
                .background(wellColor())
                .border(1.dp, lineColor(), shape)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = glow.value), Color.Transparent)))
                }
                Image(
                    painter = painterResource(R.drawable.ic_widget_on),
                    contentDescription = null,
                    modifier = Modifier.size(68.dp),
                )
            }
            Text(
                text = stringResource(R.string.anfim_update_title),
                style = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VersionPill(BuildConfig.ANFIM_VERSION, highlighted = false)
                Text("→", style = TextStyle(fontSize = 16.sp), color = subColor())
                VersionPill(update.latestVersion.orEmpty(), highlighted = true)
            }
            val locale = LocalConfiguration.current.locales[0]
            val details = listOfNotNull(
                releaseDate(update.publishedAt, locale),
                update.size.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(LocalContext.current, it) },
            ).joinToString("  ·  ")
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = TextStyle(fontSize = 12.5.sp),
                    color = subColor(),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(
                text = stringResource(R.string.anfim_update_whats_new),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = subColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 18.dp, bottom = 6.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(innerShape())
                    .background(wellColor())
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = notes.ifEmpty { stringResource(R.string.anfim_update_no_notes) },
                    style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            SheetButton(
                label = stringResource(R.string.anfim_update_download),
                filled = true,
                modifier = Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth(),
                onClick = onDownload,
            )
            SheetButton(
                label = stringResource(R.string.action_close),
                filled = false,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth(),
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun VersionPill(version: String, highlighted: Boolean) {
    Text(
        text = version,
        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (highlighted) MaterialTheme.colorScheme.primary else wellColor())
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** The description of a release without the marks of Markdown and the lines meant for the page. */
private fun plainNotes(body: String): String = body.lines()
    // The app picks the file itself, and the upload message tells nothing.
    .filterNot { "скачай файл" in it || it.trim() == "Add files via upload" }
    .joinToString("\n") { line ->
        line.trim()
            .replace(Regex("^#+\\s*"), "")
            .replace(Regex("^[-*]\\s+"), "•  ")
            .replace("**", "")
            .replace("`", "")
    }
    .trim()

private fun releaseDate(published: String?, locale: Locale): String? = runCatching {
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(published.orEmpty().take(10))
    day?.let { DateFormat.getDateInstance(DateFormat.LONG, locale).format(it) }
}.getOrNull()
