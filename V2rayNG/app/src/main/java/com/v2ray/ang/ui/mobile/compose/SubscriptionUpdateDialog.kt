package com.v2ray.ang.ui.mobile.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.MmkvManager.rememberMmkvBool
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.vm.SubscriptionUpdateViewModel

/** What to do while subscriptions are updated, in a sheet that rises from the bottom. */
@Composable
fun SubscriptionUpdateDialog(
    subId: String? = null,
    updateViewModel: SubscriptionUpdateViewModel = viewModel(),
    onLoadingStateChanged: ((Boolean) -> Unit)? = null,
    onUpdated: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var updateSubscription by rememberMmkvBool(AppConfig.PREF_UPDATE_SUBSCRIPTION, false)
    var autoTestAfterUpdateSubscription by rememberMmkvBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)
    var autoRemoveInvalidAfterTest by rememberMmkvBool(AppConfig.PREF_AUTO_REMOVE_INVALID_AFTER_TEST, false)
    var autoSortAfterTest by rememberMmkvBool(AppConfig.PREF_AUTO_SORT_AFTER_TEST, false)

    AnfimSheet(title = stringResource(R.string.title_sub_update), onDismiss = onDismiss) { close ->
        SettingsGroup(
            {
                SwitchRow(
                    title = stringResource(R.string.title_sub_update),
                    checked = updateSubscription,
                    onChange = { updateSubscription = it },
                    iconPath = AnfimIcons.REFRESH,
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.title_pref_auto_test_after_update_subscription),
                    subtitle = stringResource(R.string.summary_pref_auto_test_after_update_subscription),
                    checked = autoTestAfterUpdateSubscription,
                    onChange = { autoTestAfterUpdateSubscription = it },
                    iconPath = AnfimIcons.GAUGE,
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.title_pref_auto_remove_invalid_after_test),
                    subtitle = stringResource(R.string.summary_pref_auto_remove_invalid_after_test),
                    checked = autoRemoveInvalidAfterTest,
                    onChange = { autoRemoveInvalidAfterTest = it },
                    iconPath = AnfimIcons.TRASH,
                    enabled = autoTestAfterUpdateSubscription,
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.title_pref_auto_sort_after_test),
                    subtitle = stringResource(R.string.summary_pref_auto_sort_after_test),
                    checked = autoSortAfterTest,
                    onChange = { autoSortAfterTest = it },
                    iconPath = AnfimIcons.SWAP,
                    enabled = autoTestAfterUpdateSubscription,
                )
            },
        )
        Row(
            modifier = Modifier
                .padding(top = 14.dp, bottom = 4.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetButton(stringResource(R.string.action_cancel), filled = false, modifier = Modifier.weight(1f)) {
                close {}
            }
            SheetButton(stringResource(R.string.action_ok), filled = true, modifier = Modifier.weight(1f)) {
                close { updateViewModel.updateSubscriptions(subId, onLoadingStateChanged, onUpdated) }
            }
        }
    }
}
