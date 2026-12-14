package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.TextSheet
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.FormTextField
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.UserAssetUrlViewModel
import kotlinx.coroutines.launch
import java.io.File

class UserAssetUrlActivity : BaseComponentActivity() {
    companion object {
        const val ASSET_URL_QRCODE = "ASSET_URL_QRCODE"
    }

    private val viewModel: UserAssetUrlViewModel by viewModels()

    private val extDir by lazy { File(Utils.userAssetPath(this)) }
    private val editAssetId by lazy { intent.getStringExtra("assetId").orEmpty() }
    private lateinit var initialRemarks: String
    private lateinit var initialUrl: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()

        val assetItem = MmkvManager.decodeAsset(editAssetId)
        val assetUrlQrcode = intent.getStringExtra(ASSET_URL_QRCODE)
        val assetNameQrcode = File(assetUrlQrcode.toString()).name

        when {
            assetItem != null -> {
                initialRemarks = assetItem.remarks
                initialUrl = assetItem.url
            }

            assetUrlQrcode != null -> {
                initialRemarks = assetNameQrcode
                initialUrl = assetUrlQrcode
            }

            else -> {
                initialRemarks = ""
                initialUrl = ""
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is UserAssetUrlViewModel.UserAssetUrlViewModelEvent.SaveSuccess,
                        is UserAssetUrlViewModel.UserAssetUrlViewModelEvent.DeleteSuccess -> {
                            finish()
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        UserAssetUrlScreen(
            editAssetId = editAssetId,
            initialRemarks = initialRemarks,
            initialUrl = initialUrl,
            onBackClick = { finish() },
            onSave = { r, u -> viewModel.saveAssetUrl(editAssetId, r, u, extDir) },
            onDelete = { viewModel.deleteAssetUrl(editAssetId) }
        )
    }
}

/** The fields of a resource that are edited in a sheet of their own. */
private enum class AssetField { NAME, URL }

@Composable
fun UserAssetUrlScreen(
    editAssetId: String,
    initialRemarks: String,
    initialUrl: String,
    onBackClick: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit
) {
    var remarks by rememberSaveable(editAssetId, initialRemarks) { mutableStateOf(initialRemarks) }
    var isRemarksError by rememberSaveable(editAssetId) { mutableStateOf(false) }
    var url by rememberSaveable(editAssetId, initialUrl) { mutableStateOf(initialUrl) }
    var isUrlError by rememberSaveable(editAssetId) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(editAssetId) { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf<AssetField?>(null) }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun save() {
        val remarksErr = remarks.isBlank()
        val urlErr = url.isBlank()
        isRemarksError = remarksErr
        isUrlError = urlErr
        if (!(remarksErr || urlErr)) {
            onSave(remarks, url)
        }
    }

    SettingsPage(
        title = stringResource(R.string.title_user_asset_add_url),
        backLabel = stringResource(R.string.title_user_asset_setting),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_remarks),
                    iconPath = AnfimIcons.TEXT,
                    value = remarks.ifEmpty { null },
                    onClick = { edit = AssetField.NAME },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_url),
                    iconPath = AnfimIcons.CLOUD,
                    value = url.ifEmpty { null },
                    onClick = { edit = AssetField.URL },
                )
            },
        )
        if (isRemarksError) ErrorNote(stringResource(R.string.anfim_subset_name_required))
        if (isUrlError) ErrorNote(stringResource(R.string.toast_invalid_url))

        Spacer(Modifier.height(22.dp))
        SheetButton(
            label = stringResource(R.string.acc_save),
            filled = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = ::save,
        )

        if (editAssetId.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SettingsGroup(
                {
                    SettingsRow(
                        title = stringResource(R.string.acc_delete),
                        iconPath = AnfimIcons.TRASH,
                        danger = true,
                        onClick = { showDeleteConfirm = true },
                        chevron = false,
                    )
                },
            )
        }
    }

    when (edit) {
        AssetField.NAME -> TextSheet(
            title = stringResource(R.string.sub_setting_remarks),
            value = remarks,
            numeric = false,
            plain = true,
            onSave = {
                remarks = it
                isRemarksError = false
            },
            onDismiss = { edit = null },
        )

        AssetField.URL -> TextSheet(
            title = stringResource(R.string.title_url),
            value = url,
            numeric = false,
            onSave = {
                url = it
                isUrlError = false
            },
            onDismiss = { edit = null },
        )

        null -> Unit
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_asset_source),
            itemName = initialRemarks,
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
