package com.v2ray.ang.ui.mobile.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.enums.PingType
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.servers.ServerSort

private enum class PingEdit { TEST_URL, CONCURRENCY }

@Composable
internal fun pingTypeLabel(type: PingType): String = stringResource(
    when (type) {
        PingType.TCP -> R.string.anfim_ping_tcp
        PingType.REAL -> R.string.anfim_ping_real
        PingType.ICMP -> R.string.anfim_ping_icmp
    }
)

/** How delay is measured, the order of the lists and the check address. */
@Composable
internal fun PingPage(
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onUiSettingsChanged: () -> Unit,
) {
    var type by remember { mutableStateOf(PingType.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_PING_TYPE))) }
    var sort by remember { mutableStateOf(ServerSort.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_SERVER_SORT))) }
    var testUrl by remember { mutableStateOf(MmkvManager.decodeSettingsString(AppConfig.PREF_DELAY_TEST_URL, "").orEmpty()) }
    var concurrency by remember {
        mutableStateOf(MmkvManager.decodeSettingsString(AppConfig.PREF_REAL_PING_CONCURRENCY, "16").orEmpty())
    }
    var edit by rememberSaveable { mutableStateOf<PingEdit?>(null) }

    SettingsPage(
        title = stringResource(R.string.anfim_ping_settings),
        backLabel = stringResource(R.string.title_settings),
        onBack = onBack,
        bottomPadding = bottomPadding,
    ) {
        SectionHeader(stringResource(R.string.anfim_ping_type))
        val kinds = listOf(
            Triple(PingType.TCP, R.string.anfim_ping_tcp_note, AnfimIcons.SWAP),
            Triple(PingType.REAL, R.string.anfim_ping_real_note, AnfimIcons.ROUTE),
            Triple(PingType.ICMP, R.string.anfim_ping_icmp_note, AnfimIcons.PULSE),
        )
        SettingsGroup(
            kinds.map { (kind, note, icon) ->
                @Composable {
                    ChoiceRow(pingTypeLabel(kind), stringResource(note), icon, type == kind) {
                        type = kind
                        MmkvManager.encodeSettings(AppConfig.PREF_PING_TYPE, kind.value)
                    }
                }
            },
            inset = 60.dp,
        )

        SectionHeader(stringResource(R.string.anfim_server_order))
        SettingsGroup({
            Segmented(
                options = listOf(
                    ServerSort.SUBSCRIPTION to stringResource(R.string.anfim_sort_sub),
                    ServerSort.PING to stringResource(R.string.anfim_sort_ping),
                    ServerSort.NAME to stringResource(R.string.anfim_sort_name),
                ),
                selected = sort,
                onSelect = { chosen ->
                    sort = chosen
                    MmkvManager.encodeSettings(AppConfig.PREF_SERVER_SORT, chosen.value)
                    onUiSettingsChanged()
                },
            )
        })
        Footnote(stringResource(R.string.anfim_sort_note))

        SectionHeader(stringResource(R.string.anfim_ping_checks))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.title_pref_delay_test_url),
                    onClick = { edit = PingEdit.TEST_URL },
                    value = testUrl.ifEmpty { null },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.title_pref_real_ping_concurrency),
                    onClick = { edit = PingEdit.CONCURRENCY },
                    value = concurrency.ifEmpty { null },
                )
            },
        )
    }

    when (edit) {
        PingEdit.TEST_URL -> TextSheet(
            title = stringResource(R.string.title_pref_delay_test_url),
            value = testUrl,
            numeric = false,
            onSave = { text ->
                testUrl = text
                MmkvManager.encodeSettings(AppConfig.PREF_DELAY_TEST_URL, text)
                SettingsChangeManager.notifySettingChanged(AppConfig.PREF_DELAY_TEST_URL)
                onUiSettingsChanged()
            },
            onDismiss = { edit = null },
        )

        PingEdit.CONCURRENCY -> TextSheet(
            title = stringResource(R.string.title_pref_real_ping_concurrency),
            value = concurrency,
            numeric = true,
            onSave = { text ->
                // The test service clamps this to 1..128; a value that is not a number is not stored.
                val number = text.toIntOrNull()?.takeIf { it > 0 }
                if (number != null) {
                    concurrency = number.toString()
                    MmkvManager.encodeSettings(AppConfig.PREF_REAL_PING_CONCURRENCY, concurrency)
                    SettingsChangeManager.notifySettingChanged(AppConfig.PREF_REAL_PING_CONCURRENCY)
                    onUiSettingsChanged()
                }
            },
            onDismiss = { edit = null },
        )

        null -> Unit
    }
}
