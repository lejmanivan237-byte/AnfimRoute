package com.v2ray.ang.ui.mobile

import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.Footnote
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.AppInfo
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.AppListItem
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.ConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ItemDivider
import com.v2ray.ang.ui.mobile.compose.NavigationBarsBottomPadding
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.vm.PerAppProxyViewModel

private enum class PerAppMenuAction(@StringRes val labelRes: Int) {
    SelectAll(R.string.menu_item_select_all),
    InvertSelection(R.string.menu_item_invert_selection),
    SelectProxyApps(R.string.menu_item_select_proxy_app),
    ImportSelection(R.string.menu_item_import_proxy_app),
    ExportSelection(R.string.menu_item_export_proxy_app)
}

class PerAppProxyActivity : BaseComponentActivity() {

    private val viewModel: PerAppProxyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.loadApps()
    }

    @Composable
    override fun ScreenContent() {
        val apps by viewModel.displayedApps.collectAsStateWithLifecycle()
        val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
        val blacklist by viewModel.blacklist.collectAsStateWithLifecycle()
        val perAppProxyEnabled by viewModel.perAppProxyEnabled.collectAsStateWithLifecycle()
        val bypassApps by viewModel.bypassApps.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

        PerAppProxyScreen(
            apps = apps,
            isLoading = isLoading,
            blacklist = blacklist,
            perAppProxyEnabled = perAppProxyEnabled,
            bypassApps = bypassApps,
            searchQuery = searchQuery,
            onBackClick = { finish() },
            onPerAppProxyChanged = { viewModel.setPerAppProxyEnabled(it) },
            onBypassAppsChanged = { viewModel.setBypassAppsEnabled(it) },
            onToggleApp = { viewModel.toggle(it) },
            onSearch = { viewModel.filterApps(it) },
            onSelectAll = { viewModel.selectAll() },
            onInvertSelection = { viewModel.invertSelection() },
            onSelectProxyAuto = { viewModel.selectProxyAppAuto() },
            onImportProxyApp = { viewModel.importProxyApp() },
            onExportProxyApp = { viewModel.exportProxyApp() }
        )
    }
}

@Composable
fun PerAppProxyScreen(
    apps: List<AppInfo>,
    isLoading: Boolean,
    blacklist: Set<String>,
    perAppProxyEnabled: Boolean,
    bypassApps: Boolean,
    searchQuery: String,
    onBackClick: () -> Unit,
    onPerAppProxyChanged: (Boolean) -> Unit,
    onBypassAppsChanged: (Boolean) -> Unit,
    onToggleApp: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSelectProxyAuto: () -> Unit,
    onImportProxyApp: () -> Unit,
    onExportProxyApp: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    AppListPage(
        title = stringResource(R.string.per_app_proxy_settings),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBackClick,
        isLoading = isLoading,
        apps = apps,
        searchQuery = searchQuery,
        onSearch = onSearch,
        isChecked = { blacklist.contains(it) },
        onToggle = onToggleApp,
        onMenu = { showMenu = true },
        header = {
            SettingsGroup(
                {
                    SwitchRow(
                        title = stringResource(R.string.per_app_proxy_settings_enable),
                        checked = perAppProxyEnabled,
                        onChange = onPerAppProxyChanged,
                        iconPath = AnfimIcons.APPS,
                    )
                },
                {
                    SwitchRow(
                        title = stringResource(R.string.switch_bypass_apps_mode),
                        checked = bypassApps,
                        onChange = onBypassAppsChanged,
                        iconPath = AnfimIcons.SWAP,
                    )
                },
            )
            CollapsibleNote(stringResource(R.string.summary_pref_per_app_proxy))
        },
    )

    if (showMenu) {
        ActionSheet(
            title = stringResource(R.string.per_app_proxy_settings),
            actions = PerAppMenuAction.entries.map { action ->
                SheetAction(stringResource(action.labelRes)) {
                    when (action) {
                        PerAppMenuAction.SelectAll -> onSelectAll()
                        PerAppMenuAction.InvertSelection -> onInvertSelection()
                        PerAppMenuAction.SelectProxyApps -> onSelectProxyAuto()
                        PerAppMenuAction.ImportSelection -> onImportProxyApp()
                        PerAppMenuAction.ExportSelection -> onExportProxyApp()
                    }
                }
            },
            onDismiss = { showMenu = false },
        )
    }
}
