package com.v2ray.ang.ui.mobile

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.anfimCardSlice
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.settings.BackLink
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet
import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.v2ray.ang.R
import com.v2ray.ang.ui.TranslatorsActivity
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.ui.mobile.compose.SettingsMenuItem
import com.v2ray.ang.ui.mobile.compose.VersionInfoBlock
import com.v2ray.ang.vm.AboutViewModel

class AboutActivity : BaseComponentActivity() {

    private val viewModel: AboutViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        AboutScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onTranslatorsClick = {
                startActivity(Intent(this, TranslatorsActivity::class.java))
            }
        )
    }
}

/** The name of the app with its version, in a card. */
@Composable
internal fun VersionHero(versionText: String, appIdText: String? = null) {
    Column(
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .anfimCard()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight(750), letterSpacing = (-0.02).em),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = versionText,
            style = TextStyle(fontSize = 14.sp),
            color = subColor(),
            modifier = Modifier.padding(top = 4.dp),
        )
        if (appIdText != null) {
            Text(
                text = appIdText,
                style = TextStyle(fontSize = 12.sp),
                color = faintColor(),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun AboutScreen(
    viewModel: AboutViewModel,
    onBackClick: () -> Unit,
    onTranslatorsClick: () -> Unit
) {
    val context = LocalContext.current
    var showOssSheet by remember { mutableStateOf(false) }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPage(
        title = stringResource(R.string.title_about),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        VersionHero(versionText = viewModel.versionText, appIdText = viewModel.appIdText)
        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_source_code),
                    iconPath = AnfimIcons.CODE,
                    onClick = { viewModel.openSourceCodeUrl(context) },
                    trailingPath = AnfimIcons.EXTERNAL,
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_oss_license),
                    iconPath = AnfimIcons.FILE,
                    onClick = { showOssSheet = true },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_translators),
                    iconPath = AnfimIcons.GLOBE,
                    onClick = onTranslatorsClick,
                )
            },
        )
        Spacer(Modifier.height(14.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_pref_feedback),
                    iconPath = AnfimIcons.HELP,
                    onClick = { viewModel.openIssuesUrl(context) },
                    trailingPath = AnfimIcons.EXTERNAL,
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_tg_channel),
                    iconPath = AnfimIcons.TELEGRAM,
                    iconBrand = Color(0xFF229ED9),
                    iconFilled = true,
                    onClick = { viewModel.openTelegramChannelUrl(context) },
                    trailingPath = AnfimIcons.EXTERNAL,
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_privacy_policy),
                    iconPath = AnfimIcons.SHIELD,
                    onClick = { viewModel.openPrivacyPolicyUrl(context) },
                    trailingPath = AnfimIcons.EXTERNAL,
                )
            },
        )
    }

    if (showOssSheet) {
        AnfimSheet(title = stringResource(R.string.title_oss_license), onDismiss = { showOssSheet = false }) { _ ->
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        loadUrl("file:///android_asset/open_source_licenses.html")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            )
        }
    }
}
