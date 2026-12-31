package com.v2ray.ang.ui.mobile.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.enums.PingType
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.appearance.AppearancePage
import com.v2ray.ang.ui.mobile.appearance.AppearanceStore
import com.v2ray.ang.ui.mobile.appearance.accentLabel
import com.v2ray.ang.ui.mobile.appearance.themeLabel
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.main.component.MainDestination

private enum class SettingsPageId { ROOT, APPEARANCE, PING }

/** The settings tab: a list of sections, and the pages of the sections that live inside the tab. */
@Composable
internal fun SettingsTab(
    onNavigate: (MainDestination) -> Unit,
    onAddSubscription: () -> Unit,
    onUiSettingsChanged: () -> Unit,
    bottomPadding: PaddingValues,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPageId.ROOT) }
    BackHandler(enabled = page != SettingsPageId.ROOT) { page = SettingsPageId.ROOT }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val deeper = targetState != SettingsPageId.ROOT
            val direction = if (deeper) 1 else -1
            (slideInHorizontally(tween(300)) { direction * it / 6 } + fadeIn(tween(300))) togetherWith
                (slideOutHorizontally(tween(220)) { -direction * it / 6 } + fadeOut(tween(160)))
        },
        label = "settings-page",
    ) { current ->
        when (current) {
            SettingsPageId.ROOT -> SettingsRoot(
                onNavigate = onNavigate,
                onAddSubscription = onAddSubscription,
                onOpen = { page = it },
                bottomPadding = bottomPadding,
            )

            SettingsPageId.APPEARANCE -> AppearancePage(
                bottomPadding = bottomPadding,
                onBack = { page = SettingsPageId.ROOT },
                onUiSettingsChanged = onUiSettingsChanged,
            )

            SettingsPageId.PING -> PingPage(
                bottomPadding = bottomPadding,
                onBack = { page = SettingsPageId.ROOT },
                onUiSettingsChanged = onUiSettingsChanged,
            )
        }
    }
}

/** A setting the search can lead to: [page] is where it lives. */
private class Section(val titleRes: Int, val iconPath: String, val open: () -> Unit)

private class Searchable(val titleRes: Int, val iconPath: String, val page: SettingsPageId)

/** Settings of the other screens, so that the search leads to the screen that has them. */
private val ADVANCED_TITLES = listOf(
    R.string.title_pref_ipv6_enabled,
    R.string.title_pref_prefer_ipv6,
    R.string.title_pref_local_dns_enabled,
    R.string.title_pref_fake_dns_enabled,
    R.string.title_pref_vpn_dns,
    R.string.title_pref_append_http_proxy,
    R.string.title_pref_vpn_bypass_lan,
    R.string.title_pref_vpn_interface_address,
    R.string.title_pref_vpn_mtu,
    R.string.title_pref_use_hev_tunnel,
    R.string.title_pref_hev_tunnel_loglevel,
    R.string.title_pref_hev_tunnel_rw_timeout,
    R.string.title_pref_sniffing_enabled,
    R.string.title_pref_route_only_enabled,
    R.string.title_pref_enable_local_proxy,
    R.string.title_pref_proxy_sharing_enabled,
    R.string.title_pref_dynamic_socks_port,
    R.string.title_pref_socks_port,
    R.string.title_pref_socks_username,
    R.string.title_pref_socks_password,
    R.string.title_pref_socks_enable_udp,
    R.string.title_pref_remote_dns,
    R.string.title_pref_domestic_dns,
    R.string.title_dns_parallel_query,
    R.string.title_dns_serve_stale,
    R.string.title_pref_dns_validate_region,
    R.string.title_pref_dns_hosts,
    R.string.title_core_loglevel,
    R.string.title_outbound_domain_resolve_method,
    R.string.title_pref_hysteria_port_hopping_interval,
    R.string.title_pref_mux_enabled,
    R.string.title_pref_mux_concurrency,
    R.string.title_pref_mux_xudp_concurrency,
    R.string.title_pref_mux_xudp_quic,
    R.string.title_pref_observatory_least_ping_interval,
    R.string.title_pref_observatory_least_load_interval,
    R.string.title_pref_observatory_least_load_method,
    R.string.title_pref_observatory_least_load_sampling,
    R.string.title_pref_observatory_least_load_timeout,
    R.string.title_system_vpn_settings,
    R.string.title_pref_ip_api_url,
)

private val FRAGMENT_TITLES = listOf(
    R.string.title_pref_fragment_enabled,
    R.string.title_pref_fragment_packets,
    R.string.title_pref_fragment_length,
    R.string.title_pref_fragment_interval,
    R.string.title_pref_fragment_maxsplit,
)

private val MODE_TITLES = listOf(
    R.string.title_root_mode_enabled,
    R.string.title_root_lan_sharing,
)

private val SEARCHABLE = listOf(
    Searchable(R.string.anfim_theme, AnfimIcons.PALETTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_accent, AnfimIcons.PALETTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_backdrop, AnfimIcons.PALETTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_glass, AnfimIcons.PALETTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_radius, AnfimIcons.PALETTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_connect_button, AnfimIcons.POWER, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_text_size, AnfimIcons.TEXT, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_compact, AnfimIcons.SERVER, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_mono_ping, AnfimIcons.GAUGE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_flags, AnfimIcons.GLOBE, SettingsPageId.APPEARANCE),
    Searchable(R.string.title_pref_double_column_display, AnfimIcons.SERVER, SettingsPageId.APPEARANCE),
    Searchable(R.string.title_pref_group_all_display, AnfimIcons.SERVER, SettingsPageId.APPEARANCE),
    Searchable(R.string.title_pref_confirm_remove, AnfimIcons.TRASH, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_show_route, AnfimIcons.ROUTE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_show_provider, AnfimIcons.CLOUD, SettingsPageId.APPEARANCE),
    Searchable(R.string.title_pref_speed_enabled, AnfimIcons.GAUGE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_tab_labels, AnfimIcons.HOME, SettingsPageId.APPEARANCE),
    Searchable(R.string.title_language, AnfimIcons.GLOBE, SettingsPageId.APPEARANCE),
    Searchable(R.string.anfim_ping_type, AnfimIcons.GAUGE, SettingsPageId.PING),
    Searchable(R.string.anfim_server_order, AnfimIcons.GAUGE, SettingsPageId.PING),
    Searchable(R.string.title_pref_delay_test_url, AnfimIcons.GAUGE, SettingsPageId.PING),
    Searchable(R.string.title_pref_real_ping_concurrency, AnfimIcons.GAUGE, SettingsPageId.PING),
)

@Composable
private fun SettingsRoot(
    onNavigate: (MainDestination) -> Unit,
    onAddSubscription: () -> Unit,
    onOpen: (SettingsPageId) -> Unit,
    bottomPadding: PaddingValues,
) {
    var query by rememberSaveable { mutableStateOf("") }
    SettingsPage(
        title = stringResource(R.string.title_settings),
        backLabel = null,
        onBack = {},
        bottomPadding = bottomPadding,
    ) {
        SearchField(query) { query = it }
        val needle = query.trim()
        if (needle.isNotEmpty()) {
            SearchResults(needle, onNavigate, onAddSubscription, onOpen)
        } else {
            RootSections(onNavigate, onAddSubscription, onOpen)
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val hint = stringResource(R.string.anfim_settings_search)
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .anfimCard()
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AnfimIcons.get(AnfimIcons.SEARCH), contentDescription = null, tint = subColor(), modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(hint, style = TextStyle(fontSize = 16.sp), color = faintColor())
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            val clearLabel = stringResource(R.string.anfim_welcome_clear)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = clearLabel, role = Role.Button) { onChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AnfimIcons.get(AnfimIcons.CLOSE, 2.4f), contentDescription = clearLabel, tint = subColor(), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun RootSections(
    onNavigate: (MainDestination) -> Unit,
    onAddSubscription: () -> Unit,
    onOpen: (SettingsPageId) -> Unit,
) {
    val appearance by AppearanceStore.state.collectAsStateWithLifecycle()
    val pingType = PingType.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_PING_TYPE))

    Spacer(Modifier.height(14.dp))
    HeroRow(
        title = stringResource(R.string.anfim_appearance),
        summary = stringResource(
            R.string.anfim_appearance_summary,
            themeLabel(appearance.theme),
            accentLabel(appearance.accent),
        ),
        onClick = { onOpen(SettingsPageId.APPEARANCE) },
    )

    SectionHeader(stringResource(R.string.anfim_group_connection))
    SettingsGroup(
        {
            SettingsRow(
                stringResource(R.string.title_mode),
                { onNavigate(MainDestination.SettingsMode) },
                AnfimIcons.SWAP,
            )
        },
        { StoredSwitch(R.string.title_pref_is_booted, AppConfig.PREF_IS_BOOTED, false, AnfimIcons.POWER) },
        inset = 60.dp,
    )

    SectionHeader(stringResource(R.string.anfim_group_traffic))
    SettingsGroup(
        { SettingsRow(stringResource(R.string.per_app_proxy_settings), { onNavigate(MainDestination.PerAppProxy) }, AnfimIcons.APPS) },
        { SettingsRow(stringResource(R.string.routing_settings_title), { onNavigate(MainDestination.Routing) }, AnfimIcons.ROUTE) },
        inset = 60.dp,
    )

    SectionHeader(stringResource(R.string.anfim_tab_servers))
    SettingsGroup(
        { SettingsRow(stringResource(R.string.title_sub_setting), { onNavigate(MainDestination.Subscriptions) }, AnfimIcons.CLOUD) },
        { SettingsRow(stringResource(R.string.anfim_add_subscription), onAddSubscription, AnfimIcons.PLUS) },
        {
            SettingsRow(
                stringResource(R.string.anfim_ping_settings),
                { onOpen(SettingsPageId.PING) },
                AnfimIcons.GAUGE,
                value = pingTypeLabel(pingType),
            )
        },
        inset = 60.dp,
    )

    SectionHeader(stringResource(R.string.anfim_group_expert))
    SettingsGroup(
        { SettingsRow(stringResource(R.string.title_advanced), { onNavigate(MainDestination.SettingsAdvanced) }, AnfimIcons.SLIDERS) },
        { SettingsRow(stringResource(R.string.title_fragment_settings), { onNavigate(MainDestination.SettingsFragment) }, AnfimIcons.CUT) },
        inset = 60.dp,
    )

    SectionHeader(stringResource(R.string.anfim_group_data))
    SettingsGroup(
        { SettingsRow(stringResource(R.string.title_configuration_backup_restore), { onNavigate(MainDestination.BackupRestore) }, AnfimIcons.LAYERS) },
        { SettingsRow(stringResource(R.string.title_user_asset_setting), { onNavigate(MainDestination.UserAssets) }, AnfimIcons.FILE) },
        { SettingsRow(stringResource(R.string.anfim_logs), { onNavigate(MainDestination.Logcat) }, AnfimIcons.TEXT) },
        inset = 60.dp,
    )

    SectionHeader(stringResource(R.string.anfim_group_app))
    SettingsGroup(
        {
            SettingsRow(
                title = stringResource(R.string.title_tg_channel),
                iconPath = AnfimIcons.TELEGRAM,
                iconBrand = Color(0xFF229ED9),
                iconFilled = true,
                onClick = { onNavigate(MainDestination.TelegramChannel) },
                trailingPath = AnfimIcons.EXTERNAL,
            )
        },
        { SettingsRow(stringResource(R.string.update_check_for_update), { onNavigate(MainDestination.CheckUpdate) }, AnfimIcons.UP) },
        { SettingsRow(stringResource(R.string.title_about), { onNavigate(MainDestination.About) }, AnfimIcons.INFO) },
        inset = 60.dp,
    )
}

@Composable
private fun HeroRow(title: String, summary: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 76.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AnfimIcons.get(AnfimIcons.PALETTE),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                style = TextStyle(fontSize = 12.8.sp),
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            AnfimIcons.get(AnfimIcons.CHEVRON_RIGHT),
            contentDescription = null,
            tint = faintColor(),
            modifier = Modifier
                .mirrored()
                .size(16.dp),
        )
    }
}

/** A Russian word matches its other endings too: "маршрутизацию" finds "Маршрутизация". */
private fun matchesSearch(name: String, needle: String): Boolean =
    name.contains(needle, ignoreCase = true) ||
        needle.split(' ').filter { it.isNotEmpty() }.all { word ->
            val russian = word.all { it.lowercaseChar() in 'а'..'я' || it.lowercaseChar() == 'ё' }
            val stem = if (russian && word.length >= 5) word.dropLast(2) else word
            name.contains(stem, ignoreCase = true)
        }

/** Matches by name: the sections of the list above and the settings that live on the inner pages. */
@Composable
private fun SearchResults(
    needle: String,
    onNavigate: (MainDestination) -> Unit,
    onAddSubscription: () -> Unit,
    onOpen: (SettingsPageId) -> Unit,
) {
    val sections = listOf(
        Section(R.string.title_mode, AnfimIcons.SWAP) { onNavigate(MainDestination.SettingsMode) },
        Section(R.string.title_pref_is_booted, AnfimIcons.POWER) { onNavigate(MainDestination.SettingsAdvanced) },
        Section(R.string.per_app_proxy_settings, AnfimIcons.APPS) { onNavigate(MainDestination.PerAppProxy) },
        Section(R.string.routing_settings_title, AnfimIcons.ROUTE) { onNavigate(MainDestination.Routing) },
        Section(R.string.title_fragment_settings, AnfimIcons.CUT) { onNavigate(MainDestination.SettingsFragment) },
        Section(R.string.title_sub_setting, AnfimIcons.CLOUD) { onNavigate(MainDestination.Subscriptions) },
        Section(R.string.anfim_add_subscription, AnfimIcons.PLUS) { onAddSubscription() },
        Section(R.string.anfim_ping_settings, AnfimIcons.GAUGE) { onOpen(SettingsPageId.PING) },
        Section(R.string.title_advanced, AnfimIcons.SLIDERS) { onNavigate(MainDestination.SettingsAdvanced) },
        Section(R.string.title_configuration_backup_restore, AnfimIcons.LAYERS) { onNavigate(MainDestination.BackupRestore) },
        Section(R.string.title_user_asset_setting, AnfimIcons.FILE) { onNavigate(MainDestination.UserAssets) },
        Section(R.string.anfim_logs, AnfimIcons.TEXT) { onNavigate(MainDestination.Logcat) },
        Section(R.string.update_check_for_update, AnfimIcons.UP) { onNavigate(MainDestination.CheckUpdate) },
        Section(R.string.title_about, AnfimIcons.INFO) { onNavigate(MainDestination.About) },
        Section(R.string.anfim_appearance, AnfimIcons.PALETTE) { onOpen(SettingsPageId.APPEARANCE) },
    ) + ADVANCED_TITLES.map { title ->
        Section(title, AnfimIcons.SLIDERS) { onNavigate(MainDestination.SettingsAdvanced) }
    } + FRAGMENT_TITLES.map { title ->
        Section(title, AnfimIcons.CUT) { onNavigate(MainDestination.SettingsFragment) }
    } + MODE_TITLES.map { title ->
        Section(title, AnfimIcons.SWAP) { onNavigate(MainDestination.SettingsMode) }
    }
    val rows = buildList<@Composable () -> Unit> {
        sections.forEach { section ->
            val name = stringResource(section.titleRes)
            if (matchesSearch(name, needle)) add { SettingsRow(name, section.open, section.iconPath) }
        }
        SEARCHABLE.forEach { item ->
            val name = stringResource(item.titleRes)
            if (matchesSearch(name, needle)) add { SettingsRow(name, { onOpen(item.page) }, item.iconPath) }
        }
    }
    if (rows.isEmpty()) {
        Text(
            text = stringResource(R.string.anfim_settings_nothing),
            style = TextStyle(fontSize = 15.sp),
            color = subColor(),
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 24.dp),
        )
    } else {
        Spacer(Modifier.height(14.dp))
        SettingsGroup(rows, inset = 60.dp)
    }
}
