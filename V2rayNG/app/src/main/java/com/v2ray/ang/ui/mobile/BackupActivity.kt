package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.TextSheet
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.WebDavConfig
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.InputDialog
import com.v2ray.ang.ui.mobile.compose.InputField
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SettingsMenuItem
import com.v2ray.ang.vm.BackupViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class BackupLocation(@StringRes val labelRes: Int) {
    Local(R.string.backup_location_local),
    WebDav(R.string.backup_location_webdav)
}

class BackupActivity : HelperBaseComponentActivity() {

    private val viewModel: BackupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is BackupViewModel.BackupViewModelEvent.ShareFile -> {
                            handleShareFile(event.filePath)
                        }

                        is BackupViewModel.BackupViewModelEvent.RestoreSuccess -> {
                            SettingsManager.initApp(this@BackupActivity)
                        }

                        else -> {}
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        BackupScreen(
            isLoadingState = viewModel.isLoading,
            webDavConfigState = viewModel.webDavConfig,
            onBackupOptionSelected = { location ->
                when (location) {
                    BackupLocation.Local -> backupViaLocal()
                    BackupLocation.WebDav -> viewModel.backupViaWebDav(cacheDir, getString(R.string.app_name))
                }
            },
            onShareClick = { viewModel.shareBackup(cacheDir, getString(R.string.app_name)) },
            onRestoreOptionSelected = { location ->
                when (location) {
                    BackupLocation.Local -> restoreViaLocal()
                    BackupLocation.WebDav -> viewModel.restoreViaWebDav(cacheDir)
                }
            },
            onCleanupProfiles = viewModel::cleanupProfileStorage,
            onWebDavSave = { config -> viewModel.saveWebDavConfig(config) },
            onBackClick = { finish() }
        )
    }

    private fun handleShareFile(filePath: String) {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("application/zip")
                    .setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .putExtra(
                        Intent.EXTRA_STREAM,
                        FileProvider.getUriForFile(
                            this,
                            BuildConfig.APPLICATION_ID + ".cache",
                            File(filePath)
                        )
                    ),
                getString(R.string.title_configuration_share)
            )
        )
    }

    private fun backupViaLocal() {
        val appName = getString(R.string.app_name)
        val defaultFileName = viewModel.generateBackupFileName(appName)

        launchCreateDocument(defaultFileName) { uri ->
            if (uri != null) {
                viewModel.exportBackupToUri(cacheDir, appName, uri)
            }
        }
    }

    private fun restoreViaLocal() {
        launchFileChooser { uri ->
            if (uri != null) {
                viewModel.restoreFromUri(cacheDir, uri)
            }
        }
    }
}

/** The fields of the WebDAV settings that are edited in a sheet of their own. */
private enum class DavField { URL, USER, PASSWORD, PATH }

@Composable
fun BackupScreen(
    isLoadingState: StateFlow<Boolean>,
    webDavConfigState: StateFlow<WebDavConfig?>,
    onBackupOptionSelected: (BackupLocation) -> Unit,
    onShareClick: () -> Unit,
    onRestoreOptionSelected: (BackupLocation) -> Unit,
    onCleanupProfiles: () -> Unit,
    onWebDavSave: (WebDavConfig) -> Unit,
    onBackClick: () -> Unit
) {
    val isLoading by isLoadingState.collectAsState()
    val currentWebDavConfig by webDavConfigState.collectAsState()
    var showBackupSheet by remember { mutableStateOf(false) }
    var showRestoreSheet by remember { mutableStateOf(false) }
    var showCleanupDialog by remember { mutableStateOf(false) }
    var editField by rememberSaveable { mutableStateOf<DavField?>(null) }

    var url by remember(currentWebDavConfig) { mutableStateOf(currentWebDavConfig?.baseUrl ?: "") }
    var username by remember(currentWebDavConfig) { mutableStateOf(currentWebDavConfig?.username ?: "") }
    var password by remember(currentWebDavConfig) { mutableStateOf(currentWebDavConfig?.password ?: "") }
    var remotePath by remember(currentWebDavConfig) { mutableStateOf(currentWebDavConfig?.remoteBasePath ?: "/") }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPage(
        title = stringResource(R.string.title_configuration_backup_restore),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        if (isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_configuration_backup),
                    iconPath = AnfimIcons.LAYERS,
                    onClick = { showBackupSheet = true },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_configuration_share),
                    iconPath = AnfimIcons.UP,
                    onClick = onShareClick,
                    chevron = false,
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_configuration_restore),
                    iconPath = AnfimIcons.REFRESH,
                    onClick = { showRestoreSheet = true },
                )
            },
        )
        Spacer(Modifier.height(14.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_profile_storage_cleanup),
                    subtitle = stringResource(R.string.summary_profile_storage_cleanup),
                    iconPath = AnfimIcons.TRASH,
                    danger = true,
                    onClick = { showCleanupDialog = true },
                    chevron = false,
                )
            },
        )

        SectionHeader(stringResource(R.string.title_webdav_config_setting))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_webdav_url),
                    subtitle = url.ifEmpty { null },
                    iconPath = AnfimIcons.CLOUD,
                    onClick = { editField = DavField.URL },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_webdav_user),
                    value = username.ifEmpty { null },
                    iconPath = AnfimIcons.USER,
                    onClick = { editField = DavField.USER },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_webdav_pass),
                    value = if (password.isEmpty()) null else "••••••",
                    iconPath = AnfimIcons.LOCK,
                    onClick = { editField = DavField.PASSWORD },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_webdav_remote_path),
                    subtitle = remotePath.ifEmpty { null },
                    iconPath = AnfimIcons.FOLDER,
                    onClick = { editField = DavField.PATH },
                )
            },
        )
        Spacer(Modifier.height(18.dp))
        SheetButton(
            label = stringResource(R.string.anfim_webdav_save),
            filled = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onWebDavSave(
                    WebDavConfig(
                        baseUrl = url.trim(),
                        username = username.trim().ifEmpty { null },
                        password = password,
                        remoteBasePath = remotePath.trim().ifEmpty { AppConfig.WEBDAV_BACKUP_DIR }
                    )
                )
            },
        )
    }

    when (editField) {
        DavField.URL -> TextSheet(
            title = stringResource(R.string.title_webdav_url),
            value = url,
            numeric = false,
            onSave = { url = it },
            onDismiss = { editField = null },
        )

        DavField.USER -> TextSheet(
            title = stringResource(R.string.title_webdav_user),
            value = username,
            numeric = false,
            plain = true,
            onSave = { username = it },
            onDismiss = { editField = null },
        )

        DavField.PASSWORD -> TextSheet(
            title = stringResource(R.string.title_webdav_pass),
            value = password,
            numeric = false,
            plain = true,
            onSave = { password = it },
            onDismiss = { editField = null },
        )

        DavField.PATH -> TextSheet(
            title = stringResource(R.string.title_webdav_remote_path),
            value = remotePath,
            numeric = false,
            plain = true,
            onSave = { remotePath = it },
            onDismiss = { editField = null },
        )

        null -> Unit
    }

    if (showBackupSheet) {
        ActionSheet(
            title = stringResource(R.string.title_configuration_backup),
            actions = BackupLocation.entries.map { location ->
                SheetAction(stringResource(location.labelRes)) { onBackupOptionSelected(location) }
            },
            onDismiss = { showBackupSheet = false },
        )
    }
    if (showRestoreSheet) {
        ActionSheet(
            title = stringResource(R.string.title_configuration_restore),
            actions = BackupLocation.entries.map { location ->
                SheetAction(stringResource(location.labelRes)) { onRestoreOptionSelected(location) }
            },
            onDismiss = { showRestoreSheet = false },
        )
    }
    if (showCleanupDialog) {
        DeleteConfirmDialog(
            message = stringResource(R.string.message_profile_storage_cleanup),
            onConfirm = onCleanupProfiles,
            onDismiss = { showCleanupDialog = false }
        )
    }
}
