package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.ChoiceSheet
import com.v2ray.ang.ui.mobile.settings.Footnote
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet
import android.app.Activity
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.AppConfig.BUILTIN_OUTBOUND_TAGS
import com.v2ray.ang.AppConfig.TAG_PROXY
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.extension.nullIfBlank
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.FormDropdownField
import com.v2ray.ang.ui.mobile.compose.FormTextField
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.ui.mobile.compose.ServerSelectListDialog
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.vm.RoutingEditViewModel
import kotlinx.coroutines.launch

private val ROUTING_NETWORK_OPTIONS = listOf("tcp", "udp", "tcp,udp")

class RoutingEditActivity : BaseComponentActivity() {
    private val viewModel: RoutingEditViewModel by viewModels()

    private val position by lazy { intent.getIntExtra("position", -1) }

    private var initial: RulesetItem? = null
    private lateinit var outboundSuggestions: List<String>
    private var canUseProcess: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()

        initial = viewModel.getRoutingRuleset(position)
        outboundSuggestions = viewModel.getOutboundSuggestions()
        canUseProcess = viewModel.canUseProcessRouting()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is RoutingEditViewModel.RoutingEditViewModelEvent.SaveSuccess,
                        is RoutingEditViewModel.RoutingEditViewModelEvent.DeleteSuccess -> {
                            finish()
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        RoutingEditScreen(
            position = position,
            initial = initial,
            outboundSuggestions = outboundSuggestions,
            canUseProcess = canUseProcess,
            onBackClick = { finish() },
            onSave = { ruleset -> viewModel.saveRuleset(position, ruleset) },
            onDelete = { viewModel.deleteRuleset(position) }
        )
    }
}

@Composable
fun RoutingEditScreen(
    position: Int,
    initial: RulesetItem?,
    outboundSuggestions: List<String>,
    canUseProcess: Boolean,
    onBackClick: () -> Unit,
    onSave: (RulesetItem) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val processSelectTitle = stringResource(R.string.routing_settings_process_select)
    val scrollState = rememberScrollState()

    val initialName = ruleTitle(initial?.remarks)
    var remarks by rememberSaveable { mutableStateOf(initialName) }
    var isRemarksError by rememberSaveable { mutableStateOf(false) }
    var locked by rememberSaveable { mutableStateOf(initial?.locked == true) }
    var domain by rememberSaveable { mutableStateOf(initial?.domain?.joinToString(",") ?: "") }
    var ip by rememberSaveable { mutableStateOf(initial?.ip?.joinToString(",") ?: "") }
    var processText by rememberSaveable { mutableStateOf(initial?.process?.joinToString(",") ?: "") }
    var protocol by rememberSaveable { mutableStateOf(initial?.protocol?.joinToString(",") ?: "") }
    var network by rememberSaveable { mutableStateOf(initial?.network ?: "") }
    var port by rememberSaveable { mutableStateOf(initial?.port ?: "") }
    var outboundTag by rememberSaveable {
        mutableStateOf(initial?.outboundTag ?: BUILTIN_OUTBOUND_TAGS.first())
    }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showOutboundDialog by rememberSaveable { mutableStateOf(false) }
    var showNetworkSheet by rememberSaveable { mutableStateOf(false) }
    var showOutboundSheet by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf<RuleField?>(null) }
    val selectedNetwork = network.ifBlank { "tcp,udp" }

    val processPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val selectedPackages = AppPickerActivity.getSelectedPackages(result.data)
            processText = selectedPackages.joinToString(",")
        }
    }

    fun buildRuleset(): RulesetItem {
        val rulesetItem = SettingsManager.getRoutingRuleset(position) ?: RulesetItem()
        rulesetItem.apply {
            this.remarks = remarks
            this.locked = locked
            this.domain = domain.nullIfBlank()
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
            this.ip = ip.nullIfBlank()
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
            this.process = processText.nullIfBlank()
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
            this.protocol = protocol.nullIfBlank()
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
            this.port = port.nullIfBlank()
            this.network = network.nullIfBlank()
            this.outboundTag = outboundTag.trim().ifEmpty { TAG_PROXY }
        }
        return rulesetItem
    }

    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun save() {
        val remarksErr = remarks.isBlank()
        isRemarksError = remarksErr
        if (!remarksErr) {
            onSave(buildRuleset())
        }
    }

    SettingsPage(
        title = stringResource(R.string.routing_settings_rule_title),
        backLabel = stringResource(R.string.routing_settings_title),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_remarks),
                    iconPath = AnfimIcons.TEXT,
                    value = remarks.ifEmpty { null },
                    onClick = { edit = RuleField.NAME },
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.routing_settings_locked),
                    checked = locked,
                    onChange = { locked = it },
                )
            },
        )
        if (isRemarksError) ErrorNote(stringResource(R.string.anfim_subset_name_required))
        Footnote(stringResource(R.string.routing_settings_tips))

        Spacer(Modifier.height(14.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_domain),
                    value = domain.ifEmpty { null },
                    onClick = { edit = RuleField.DOMAIN },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_ip),
                    value = ip.ifEmpty { null },
                    onClick = { edit = RuleField.IP },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_process),
                    value = processText.ifEmpty { null },
                    enabled = canUseProcess,
                    onClick = { edit = RuleField.PROCESS },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_port),
                    value = port.ifEmpty { null },
                    onClick = { edit = RuleField.PORT },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_protocol),
                    value = protocol.ifEmpty { null },
                    onClick = { edit = RuleField.PROTOCOL },
                )
            },
        )
        Footnote(stringResource(R.string.routing_settings_comma_tip))
        if (canUseProcess) {
            Spacer(Modifier.height(10.dp))
            SettingsGroup(
                {
                    SettingsRow(
                        title = processSelectTitle,
                        iconPath = AnfimIcons.APPS,
                        onClick = {
                            val current = processText
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                            processPickerLauncher.launch(
                                AppPickerActivity.createIntent(
                                    context = context,
                                    selectedPackages = current,
                                    title = processSelectTitle
                                )
                            )
                        },
                    )
                },
            )
        }

        Spacer(Modifier.height(14.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_network),
                    value = selectedNetwork,
                    onClick = { showNetworkSheet = true },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.routing_settings_outbound_tag),
                    value = outboundTag.ifEmpty { null },
                    onClick = { showOutboundSheet = true },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.anfim_rule_pick_server),
                    iconPath = AnfimIcons.SERVER,
                    onClick = { showOutboundDialog = true },
                )
            },
        )

        Spacer(Modifier.height(22.dp))
        SheetButton(
            label = stringResource(R.string.acc_save),
            filled = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = ::save,
        )

        if (position >= 0) {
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
        RuleField.NAME -> TextSheet(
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

        RuleField.DOMAIN -> TextSheet(
            title = stringResource(R.string.routing_settings_domain),
            value = domain,
            numeric = false,
            plain = true,
            multiline = true,
            onSave = { domain = it.asCommaList() },
            onDismiss = { edit = null },
        )

        RuleField.IP -> TextSheet(
            title = stringResource(R.string.routing_settings_ip),
            value = ip,
            numeric = false,
            plain = true,
            multiline = true,
            onSave = { ip = it.asCommaList() },
            onDismiss = { edit = null },
        )

        RuleField.PROCESS -> TextSheet(
            title = stringResource(R.string.routing_settings_process),
            value = processText,
            numeric = false,
            plain = true,
            multiline = true,
            onSave = { processText = it.asCommaList() },
            onDismiss = { edit = null },
        )

        RuleField.PORT -> TextSheet(
            title = stringResource(R.string.routing_settings_port),
            value = port,
            numeric = false,
            plain = true,
            onSave = { port = it },
            onDismiss = { edit = null },
        )

        RuleField.PROTOCOL -> TextSheet(
            title = stringResource(R.string.routing_settings_protocol),
            value = protocol,
            numeric = false,
            plain = true,
            onSave = { protocol = it.asCommaList() },
            onDismiss = { edit = null },
        )

        null -> Unit
    }

    if (showNetworkSheet) {
        ChoiceSheet(
            title = stringResource(R.string.routing_settings_network),
            options = ROUTING_NETWORK_OPTIONS.map { it to it },
            selected = selectedNetwork,
            onPick = { network = it },
            onDismiss = { showNetworkSheet = false },
        )
    }
    if (showOutboundSheet) {
        val tags = (BUILTIN_OUTBOUND_TAGS.toList() + outboundTag).filter { it.isNotEmpty() }.distinct()
        ChoiceSheet(
            title = stringResource(R.string.routing_settings_outbound_tag),
            options = tags.map { it to it },
            selected = outboundTag,
            onPick = { outboundTag = it },
            onDismiss = { showOutboundSheet = false },
        )
    }
    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_routing_rule),
            itemName = initialName,
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
    if (showOutboundDialog) {
        ServerSelectListDialog(
            title = stringResource(R.string.routing_settings_outbound_tag),
            options = outboundSuggestions,
            selectedOption = outboundTag,
            onSelected = {
                outboundTag = it
                showOutboundDialog = false
            },
            onDismiss = { showOutboundDialog = false }
        )
    }
}

/** The fields of a rule that are edited in a sheet of their own. */
private enum class RuleField { NAME, DOMAIN, IP, PROCESS, PORT, PROTOCOL }

/** A list typed over several lines reads as one separated by commas. */
private fun String.asCommaList(): String =
    split('\n').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
