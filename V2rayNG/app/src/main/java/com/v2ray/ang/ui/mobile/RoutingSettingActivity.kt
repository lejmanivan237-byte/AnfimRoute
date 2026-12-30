package com.v2ray.ang.ui.mobile

import com.v2ray.ang.ui.mobile.settings.isCustomConfigSelected
import com.v2ray.ang.ui.mobile.settings.CustomConfigNote
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.AppConfig
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.compose.reorderableDragHandle
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.cardShape
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.settings.AnfimSwitch
import com.v2ray.ang.ui.mobile.settings.BackLink
import com.v2ray.ang.ui.mobile.settings.ChoiceSheet
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.enums.RoutingType
import com.v2ray.ang.ui.mobile.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.ItemDivider
import com.v2ray.ang.ui.mobile.compose.NavigationBarsBottomPadding
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SettingsListItem
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.vm.RoutingSettingsViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private enum class RoutingMenuAction(@StringRes val labelRes: Int) {
    ImportPredefined(R.string.routing_settings_import_predefined_rulesets),
    ImportClipboard(R.string.routing_settings_import_rulesets_from_clipboard),
    ImportQRCode(R.string.routing_settings_import_rulesets_from_qrcode),
    ExportClipboard(R.string.routing_settings_export_rulesets_to_clipboard)
}

private enum class RoutingPreset(val type: RoutingType, @StringRes val labelRes: Int) {
    ChinaWhitelist(RoutingType.WHITE, R.string.routing_preset_china_whitelist),
    ChinaBlacklist(RoutingType.BLACK, R.string.routing_preset_china_blacklist),
    Global(RoutingType.GLOBAL, R.string.routing_preset_global),
    IranWhitelist(RoutingType.WHITE_IRAN, R.string.routing_preset_iran_whitelist),
    RussiaWhitelist(RoutingType.WHITE_RUSSIA, R.string.routing_preset_russia_whitelist)
}

class RoutingSettingActivity : HelperBaseComponentActivity() {
    private val viewModel: RoutingSettingsViewModel by viewModels()

    private var routingOnOpen = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        routingOnOpen = savedInstanceState?.getString(STATE_ROUTING) ?: storedRouting()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ROUTING, routingOnOpen)
    }

    /** The core reads the rules on start only, so a running connection has to be started again. */
    override fun onPause() {
        // Compared as stored, which covers editing, deleting, moving and importing alike.
        if (isFinishing && storedRouting() != routingOnOpen) SettingsChangeManager.makeRestartService()
        super.onPause()
    }

    private fun storedRouting(): String =
        MmkvManager.decodeSettingsString(AppConfig.PREF_ROUTING_RULESET).orEmpty() + "|" +
            MmkvManager.decodeSettingsString(AppConfig.PREF_ROUTING_DOMAIN_STRATEGY).orEmpty()

    private companion object {
        const val STATE_ROUTING = "routing_on_open"
    }

    @Composable
    override fun ScreenContent() {
        RoutingSettingScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onAddRule = { startActivity(Intent(this, RoutingEditActivity::class.java)) },
            onEditRule = { position ->
                startActivity(Intent(this, RoutingEditActivity::class.java).putExtra("position", position))
            },
            onDomainStrategySelected = { value -> viewModel.setDomainStrategy(value) },
            onImportPredefined = { type -> viewModel.importPredefined(type) },
            onImportClipboard = { viewModel.importFromClipboard() },
            onImportQRcode = { importQRcode() },
            onExportClipboard = { viewModel.exportToClipboard() }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    private fun importQRcode() {
        launchQRCodeScanner { scanResult ->
            if (scanResult != null) {
                viewModel.importRulesets(scanResult)
            }
        }
    }
}

@Composable
fun RoutingSettingScreen(
    viewModel: RoutingSettingsViewModel,
    onBackClick: () -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (Int) -> Unit,
    onDomainStrategySelected: (String) -> Unit,
    onImportPredefined: (RoutingType) -> Unit,
    onImportClipboard: () -> Unit,
    onImportQRcode: () -> Unit,
    onExportClipboard: () -> Unit
) {
    val rulesets by viewModel.rulesetsFlow.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val domainStrategy by viewModel.domainStrategy.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showStrategySheet by remember { mutableStateOf(false) }
    val customConfig = remember { isCustomConfigSelected() }

    val domainStrategies = stringArrayResource(R.array.routing_domain_strategy).toList()
    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        // Lazy list indices include the preceding non-rule content, so resolve the stable rule keys.
        val fromIndex = rulesets.indexOfFirst { it.id == from.key }
        val toIndex = rulesets.indexOfFirst { it.id == to.key }
        viewModel.move(fromIndex, toIndex)
    }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
            ) {
                BackLink(stringResource(R.string.title_settings), onBackClick)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.routing_settings_title),
                        style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    SubAction(
                        iconPath = AnfimIcons.PLUS,
                        description = stringResource(R.string.acc_add_rule),
                        onClick = onAddRule,
                    )
                    Spacer(Modifier.width(8.dp))
                    SubAction(
                        iconPath = AnfimIcons.MORE,
                        description = stringResource(R.string.acc_more),
                        onClick = { showMenu = true },
                    )
                }
                if (isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = navigationBottom + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (customConfig) {
                        item(key = "custom_note") { CustomConfigNote() }
                    }
                    item(key = "domain_strategy") {
                        SettingsGroup(
                            {
                                SettingsRow(
                                    title = stringResource(R.string.routing_settings_domain_strategy),
                                    value = domainStrategy,
                                    onClick = { showStrategySheet = true },
                                )
                            },
                        )
                    }
                    item(key = "rules_title") {
                        SectionHeader(stringResource(R.string.routing_settings_rule_title))
                    }
                    itemsIndexed(
                        items = rulesets,
                        key = { _, ruleset -> ruleset.id }
                    ) { index, ruleset ->
                        ReorderableItem(reorderableState, key = ruleset.id) { isDragging ->
                            val lift by animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "rule-lift")
                            RuleCard(
                                ruleset = ruleset,
                                modifier = Modifier
                                    .shadow(lift, cardShape())
                                    .then(reorderableDragHandle()),
                                onEdit = { onEditRule(index) },
                                onEnabledChange = { checked ->
                                    val updated = ruleset.copy(enabled = checked)
                                    viewModel.update(index, updated)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMenu) {
        AnfimSheet(title = stringResource(R.string.routing_settings_title), onDismiss = { showMenu = false }) { close ->
            val rows = RoutingMenuAction.entries.map { action ->
                val row: @Composable () -> Unit = {
                    SettingsRow(
                        title = stringResource(action.labelRes),
                        onClick = {
                            close {
                                when (action) {
                                    RoutingMenuAction.ImportPredefined -> showPresetSheet = true
                                    RoutingMenuAction.ImportClipboard -> onImportClipboard()
                                    RoutingMenuAction.ImportQRCode -> onImportQRcode()
                                    RoutingMenuAction.ExportClipboard -> onExportClipboard()
                                }
                            }
                        },
                        chevron = false,
                    )
                }
                row
            }
            SettingsGroup(rows)
        }
    }
    if (showPresetSheet) {
        AnfimSheet(
            title = stringResource(R.string.routing_settings_import_predefined_rulesets),
            onDismiss = { showPresetSheet = false },
        ) { close ->
            val rows = RoutingPreset.entries.map { preset ->
                val row: @Composable () -> Unit = {
                    SettingsRow(
                        title = stringResource(preset.labelRes),
                        onClick = { close { onImportPredefined(preset.type) } },
                        chevron = false,
                    )
                }
                row
            }
            SettingsGroup(rows)
        }
    }
    if (showStrategySheet) {
        ChoiceSheet(
            title = stringResource(R.string.routing_settings_domain_strategy),
            options = domainStrategies.map { it to it },
            selected = domainStrategy,
            onPick = onDomainStrategySelected,
            onDismiss = { showStrategySheet = false },
        )
    }
}

/** One rule: its name, what it matches and where it leads, with its switch. A tap edits it. */
@Composable
private fun RuleCard(
    ruleset: RulesetItem,
    modifier: Modifier,
    onEdit: () -> Unit,
    onEnabledChange: (Boolean) -> Unit
) {
    val enabled = ruleset.enabled ?: false
    Row(
        modifier = modifier
            .fillMaxWidth()
            .anfimCard()
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ruleTitle(ruleset.remarks),
                    style = TextStyle(fontSize = 16.2.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (ruleset.locked == true) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_lock_24dp),
                        contentDescription = stringResource(R.string.acc_locked),
                        modifier = Modifier.size(15.dp),
                        tint = subColor()
                    )
                }
            }
            val domainIpInfo = (ruleset.domain ?: ruleset.ip ?: ruleset.process ?: ruleset.port)?.toString() ?: ""
            if (domainIpInfo.isNotEmpty()) {
                Text(
                    text = domainIpInfo,
                    style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = subColor(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (!ruleset.outboundTag.isNullOrEmpty()) {
                Text(
                    text = ruleset.outboundTag,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = colorConfigType,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .clip(CircleShape)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onEnabledChange)
                .padding(4.dp)
        ) {
            AnfimSwitch(enabled)
        }
    }
}
