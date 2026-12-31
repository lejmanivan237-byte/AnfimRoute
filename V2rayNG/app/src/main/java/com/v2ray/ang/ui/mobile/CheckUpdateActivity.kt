package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.CheckUpdateViewModel

class CheckUpdateActivity : BaseComponentActivity() {

    private val viewModel: CheckUpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            viewModel.checkForUpdates()
        }
    }

    @Composable
    override fun ScreenContent() {
        CheckUpdateScreen(viewModel = viewModel, onBackClick = { finish() })
    }
}

@Composable
fun CheckUpdateScreen(
    viewModel: CheckUpdateViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val updateResult by viewModel.updateResult.collectAsStateWithLifecycle()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPage(
        title = stringResource(R.string.update_check_for_update),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        if (isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        VersionHero(versionText = viewModel.versionText)
        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.update_check_for_update),
                    iconPath = AnfimIcons.REFRESH,
                    onClick = { viewModel.checkForUpdates() },
                    chevron = false,
                )
            },
        )
    }

    val result = updateResult
    if (showUpdateDialog && result != null) {
        UpdateDialog(
            update = result,
            onDownload = {
                viewModel.dismissUpdateDialog()
                result.downloadUrl?.let { Utils.openUri(context, it) }
            },
            onClose = { viewModel.dismissUpdateDialog() },
        )
    }
}
