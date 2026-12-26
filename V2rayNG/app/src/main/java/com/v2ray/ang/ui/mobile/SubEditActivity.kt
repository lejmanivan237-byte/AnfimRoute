package com.v2ray.ang.ui.mobile

import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.extension.toLongEx
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.ConfirmDialog
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ServerSelectListDialog
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.HomeLogic
import com.v2ray.ang.ui.mobile.settings.Segmented
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.ui.mobile.settings.SheetButton
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.ui.mobile.settings.TextSheet
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.SubEditViewModel
import kotlinx.coroutines.launch

class SubEditActivity : BaseComponentActivity() {
    private val viewModel: SubEditViewModel by viewModels()

    private val editSubId by lazy { intent.getStringExtra("subId").orEmpty() }
    private lateinit var suggestions: List<String>
    private lateinit var subItem: SubscriptionItem

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()

        suggestions = viewModel.getProfileSuggestions()
        subItem = viewModel.loadSubscription(editSubId)
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is SubEditViewModel.SubEditViewModelEvent.SaveSuccess,
                        is SubEditViewModel.SubEditViewModelEvent.DeleteSuccess -> {
                            finish()
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        SubEditScreen(
            editSubId = editSubId,
            initial = subItem,
            profileSuggestions = suggestions,
            onBackClick = { finish() },
            onSave = { item -> viewModel.saveSubscription(editSubId, item) },
            onDelete = { viewModel.deleteSubscription(editSubId) }
        )
    }
}

/** The fields that are edited in a sheet of their own. */
private enum class SubField { NAME, URL, USER_AGENT, HEADERS, FILTER, INTERVAL }

private val IntervalPresets = listOf(30L, 60L, 120L, 360L, 720L, 1440L)

@Composable
private fun intervalLabel(minutes: Long): String =
    if (minutes >= 60L && minutes % 60L == 0L) {
        stringResource(R.string.anfim_interval_hours, minutes / 60L)
    } else {
        stringResource(R.string.anfim_interval_minutes, minutes)
    }

@Composable
internal fun ErrorNote(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
    )
}

/** The settings of one subscription, in the look of the rest of the app. */
@Composable
fun SubEditScreen(
    editSubId: String,
    initial: SubscriptionItem,
    profileSuggestions: List<String>,
    onBackClick: () -> Unit,
    onSave: (SubscriptionItem) -> Unit,
    onDelete: () -> Unit
) {
    var remarks by rememberSaveable { mutableStateOf(initial.remarks.orEmpty()) }
    var isRemarksError by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf(initial.url.orEmpty()) }
    var isUrlError by rememberSaveable { mutableStateOf(false) }
    var userAgent by rememberSaveable { mutableStateOf(initial.userAgent.orEmpty()) }
    var requestHeaders by rememberSaveable { mutableStateOf(initial.requestHeaders.orEmpty()) }
    var filter by rememberSaveable { mutableStateOf(initial.filter ?: "") }
    var enabled by rememberSaveable { mutableStateOf(initial.enabled) }
    var autoUpdate by rememberSaveable { mutableStateOf(initial.autoUpdate) }
    var updateInterval by rememberSaveable { mutableStateOf(initial.updateInterval.toString()) }
    var isUpdateIntervalError by rememberSaveable { mutableStateOf(false) }
    var allowInsecureUrl by rememberSaveable { mutableStateOf(initial.allowInsecureUrl) }
    var prevProfile by rememberSaveable { mutableStateOf(initial.prevProfile ?: "") }
    var nextProfile by rememberSaveable { mutableStateOf(initial.nextProfile ?: "") }

    var edit by rememberSaveable { mutableStateOf<SubField?>(null) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    var showPrevProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showNextProfileDialog by rememberSaveable { mutableStateOf(false) }
    val confirmRemove = MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, true)
    // The list shows the provider's title in place of the importer's placeholder; so does this page.
    val providerTitle = initial.usageInfo?.title
    val shownName = HomeLogic.displayName(remarks, providerTitle)

    fun resetToDefaults() {
        val defaults = SubscriptionItem()
        // The provider's own name is the stock one; without it there is nothing to go back to.
        if (!providerTitle.isNullOrBlank()) remarks = HomeLogic.PLACEHOLDER_SUBSCRIPTION_NAME
        isRemarksError = false
        userAgent = defaults.userAgent.orEmpty()
        requestHeaders = defaults.requestHeaders.orEmpty()
        filter = defaults.filter ?: ""
        enabled = defaults.enabled
        autoUpdate = defaults.autoUpdate
        updateInterval = defaults.updateInterval.toString()
        isUpdateIntervalError = false
        allowInsecureUrl = defaults.allowInsecureUrl
        prevProfile = defaults.prevProfile ?: ""
        nextProfile = defaults.nextProfile ?: ""
    }

    fun buildSubItem(): SubscriptionItem {
        val subItem = MmkvManager.decodeSubscription(editSubId) ?: SubscriptionItem()
        subItem.remarks = remarks
        subItem.url = url
        subItem.userAgent = userAgent
        subItem.requestHeaders = requestHeaders
        subItem.filter = filter
        subItem.enabled = enabled
        subItem.autoUpdate = autoUpdate
        subItem.updateInterval = updateInterval.toLongEx()
        subItem.prevProfile = prevProfile
        subItem.nextProfile = nextProfile
        subItem.allowInsecureUrl = allowInsecureUrl
        return subItem
    }

    fun save() {
        val remarksErr = remarks.isBlank()
        val urlErr = url.isNotEmpty() && (
                !Utils.isValidUrl(url) || (!Utils.isValidSubUrl(url) && !allowInsecureUrl)
                )
        val intervalErr = autoUpdate && updateInterval.toLongEx() < AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES

        isRemarksError = remarksErr
        isUrlError = urlErr
        isUpdateIntervalError = intervalErr

        if (!(remarksErr || urlErr || intervalErr)) {
            onSave(buildSubItem())
        }
    }

    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val minutes = updateInterval.toLongEx()

    SettingsPage(
        title = stringResource(R.string.anfim_sub_settings),
        backLabel = stringResource(R.string.anfim_tab_servers),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 24.dp),
    ) {
        SectionHeader(stringResource(R.string.anfim_subset_main))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.anfim_subset_name),
                    iconPath = AnfimIcons.TEXT,
                    value = shownName.ifEmpty { null },
                    onClick = { edit = SubField.NAME },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.anfim_subset_link),
                    iconPath = AnfimIcons.CLOUD,
                    value = url.ifEmpty { null },
                    onClick = { edit = SubField.URL },
                )
            },
        )
        if (isRemarksError) ErrorNote(stringResource(R.string.anfim_subset_name_required))
        if (isUrlError) ErrorNote(stringResource(R.string.toast_invalid_url))

        SectionHeader(stringResource(R.string.anfim_subset_update))
        SettingsGroup(
            {
                SwitchRow(
                    title = stringResource(R.string.sub_setting_enable),
                    checked = enabled,
                    onChange = { enabled = it },
                    iconPath = AnfimIcons.REFRESH,
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.sub_auto_update),
                    checked = autoUpdate,
                    onChange = { autoUpdate = it },
                    iconPath = AnfimIcons.GLOBE,
                )
            },
        )

        AnimatedVisibility(visible = autoUpdate) {
            Column {
                SectionHeader(stringResource(R.string.anfim_subset_interval))
                SettingsGroup(
                    {
                        Segmented(
                            options = IntervalPresets.take(3).map { it to intervalLabel(it) },
                            selected = minutes,
                            onSelect = {
                                updateInterval = it.toString()
                                isUpdateIntervalError = false
                            },
                        )
                    },
                    {
                        Segmented(
                            options = IntervalPresets.drop(3).map { it to intervalLabel(it) },
                            selected = minutes,
                            onSelect = {
                                updateInterval = it.toString()
                                isUpdateIntervalError = false
                            },
                        )
                    },
                    {
                        SettingsRow(
                            title = stringResource(R.string.anfim_subset_custom_interval),
                            value = intervalLabel(minutes),
                            onClick = { edit = SubField.INTERVAL },
                        )
                    },
                )
                if (isUpdateIntervalError) ErrorNote(stringResource(R.string.toast_invalid_update_interval))
            }
        }

        SectionHeader(stringResource(R.string.anfim_subset_advanced))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_user_agent),
                    value = userAgent.ifEmpty { null },
                    onClick = { edit = SubField.USER_AGENT },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_request_headers),
                    value = requestHeaders.ifEmpty { null },
                    onClick = { edit = SubField.HEADERS },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_filter),
                    value = filter.ifEmpty { null },
                    onClick = { edit = SubField.FILTER },
                )
            },
            {
                SwitchRow(
                    title = stringResource(R.string.sub_allow_insecure_url),
                    checked = allowInsecureUrl,
                    onChange = { allowInsecureUrl = it },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_pre_profile),
                    value = prevProfile.ifEmpty { null },
                    onClick = { showPrevProfileDialog = true },
                )
            },
            {
                SettingsRow(
                    title = stringResource(R.string.sub_setting_next_profile),
                    value = nextProfile.ifEmpty { null },
                    onClick = { showNextProfileDialog = true },
                )
            },
        )

        Spacer(Modifier.height(18.dp))
        SettingsGroup(
            {
                SettingsRow(
                    title = stringResource(R.string.anfim_subset_reset),
                    subtitle = stringResource(R.string.anfim_subset_reset_hint),
                    iconPath = AnfimIcons.REFRESH,
                    onClick = { showResetConfirm = true },
                    chevron = false,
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

        if (editSubId.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SettingsGroup(
                {
                    SettingsRow(
                        title = stringResource(R.string.anfim_delete_sub),
                        iconPath = AnfimIcons.TRASH,
                        danger = true,
                        onClick = { if (confirmRemove) showDeleteConfirm = true else onDelete() },
                        chevron = false,
                    )
                },
            )
        }
    }

    when (edit) {
        SubField.NAME -> TextSheet(
            title = stringResource(R.string.anfim_subset_name),
            value = shownName,
            numeric = false,
            plain = true,
            onSave = {
                remarks = it
                isRemarksError = false
            },
            onDismiss = { edit = null },
        )

        SubField.URL -> TextSheet(
            title = stringResource(R.string.anfim_subset_link),
            value = url,
            numeric = false,
            onSave = {
                url = it
                isUrlError = false
            },
            onDismiss = { edit = null },
        )

        SubField.USER_AGENT -> TextSheet(
            title = stringResource(R.string.sub_setting_user_agent),
            value = userAgent,
            numeric = false,
            plain = true,
            onSave = { userAgent = it },
            onDismiss = { edit = null },
        )

        SubField.HEADERS -> TextSheet(
            title = stringResource(R.string.sub_setting_request_headers),
            value = requestHeaders,
            numeric = false,
            plain = true,
            onSave = { requestHeaders = it },
            onDismiss = { edit = null },
        )

        SubField.FILTER -> TextSheet(
            title = stringResource(R.string.sub_setting_filter),
            value = filter,
            numeric = false,
            plain = true,
            onSave = { filter = it },
            onDismiss = { edit = null },
        )

        SubField.INTERVAL -> TextSheet(
            title = stringResource(R.string.anfim_subset_custom_interval),
            value = updateInterval,
            numeric = true,
            onSave = {
                updateInterval = it
                isUpdateIntervalError = false
            },
            onDismiss = { edit = null },
        )

        null -> Unit
    }

    if (showResetConfirm) {
        ConfirmDialog(
            message = stringResource(R.string.anfim_subset_reset_message),
            onConfirm = {
                showResetConfirm = false
                resetToDefaults()
            },
            onDismiss = { showResetConfirm = false }
        )
    }
    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = initial.remarks,
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
    if (showPrevProfileDialog) {
        ServerSelectListDialog(
            title = stringResource(R.string.sub_setting_pre_profile),
            options = profileSuggestions,
            selectedOption = prevProfile,
            clearable = true,
            onSelected = {
                prevProfile = it
                showPrevProfileDialog = false
            },
            onDismiss = { showPrevProfileDialog = false }
        )
    }
    if (showNextProfileDialog) {
        ServerSelectListDialog(
            title = stringResource(R.string.sub_setting_next_profile),
            options = profileSuggestions,
            selectedOption = nextProfile,
            clearable = true,
            onSelected = {
                nextProfile = it
                showNextProfileDialog = false
            },
            onDismiss = { showNextProfileDialog = false }
        )
    }
}
