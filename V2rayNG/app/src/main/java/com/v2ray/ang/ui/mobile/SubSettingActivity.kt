package com.v2ray.ang.ui.mobile

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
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
import com.v2ray.ang.ui.mobile.home.HomeLogic
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.cardShape
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.wellColor
import com.v2ray.ang.ui.mobile.settings.AnfimSwitch
import com.v2ray.ang.ui.mobile.settings.BackLink
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.MmkvManager.rememberMmkvBool
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ItemDivider
import com.v2ray.ang.ui.mobile.compose.NavigationBarsBottomPadding
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.SubscriptionsViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private enum class SubscriptionShareAction(@StringRes val labelRes: Int) {
    QRCode(R.string.share_subscription_qrcode),
    Clipboard(R.string.share_subscription_clipboard)
}

private data class SubscriptionDeleteTarget(val guid: String, val name: String)

class SubSettingActivity : BaseComponentActivity() {
    private val viewModel: SubscriptionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
        SubSettingScreen(
            viewModel = viewModel,
            isLoading = isLoading,
            onBackClick = { finish() },
            onAddClick = { startActivity(Intent(this, SubEditActivity::class.java)) },
            onSubUpdate = { viewModel.updateSubscriptions() },
            onSingleSubUpdate = { subId -> viewModel.updateSubscriptions(subId) },
            onEditSub = { subId ->
                startActivity(Intent(this, SubEditActivity::class.java).putExtra("subId", subId))
            },
            onRemoveSub = { subId -> removeSub(subId) },
            onShareQRCode = viewModel::shareQRCode,
            onShareClipboard = { url -> viewModel.shareClipboard(url) }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    private fun removeSub(subId: String) {
        viewModel.remove(subId)
    }
}

@Composable
fun SubSettingScreen(
    viewModel: SubscriptionsViewModel,
    isLoading: Boolean,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onSubUpdate: () -> Unit,
    onSingleSubUpdate: (String) -> Unit,
    onEditSub: (String) -> Unit,
    onRemoveSub: (String) -> Unit,
    onShareQRCode: (String) -> Unit,
    onShareClipboard: (String) -> Unit
) {
    val subscriptions by viewModel.subsFlow.collectAsStateWithLifecycle()
    var showUpdateDialog by remember { mutableStateOf(false) }
    var pendingUpdateSubId by remember { mutableStateOf<String?>(null) }
    var removeTarget by remember { mutableStateOf<SubscriptionDeleteTarget?>(null) }
    val confirmRemove = MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, false)

    var shareTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val qrCodeBitmap by viewModel.qrCode.collectAsStateWithLifecycle()

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        viewModel.move(from.index, to.index)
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
                        text = stringResource(R.string.title_sub_setting),
                        style = TextStyle(fontSize = 25.6.sp, fontWeight = FontWeight(750), letterSpacing = (-0.03).em),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    SubAction(
                        iconPath = AnfimIcons.REFRESH,
                        description = stringResource(R.string.acc_update_subscriptions),
                        onClick = {
                            pendingUpdateSubId = null
                            showUpdateDialog = true
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    SubAction(
                        iconPath = AnfimIcons.PLUS,
                        description = stringResource(R.string.acc_add_subscription),
                        onClick = onAddClick,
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
                    itemsIndexed(
                        items = subscriptions,
                        key = { _, item -> item.guid }
                    ) { _, subCache ->
                        ReorderableItem(reorderableState, key = subCache.guid) { isDragging ->
                            val lift by animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "sub-lift")
                            val subscription = subCache.subscription
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(lift, cardShape())
                                    .anfimCard()
                                    .then(reorderableDragHandle())
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = HomeLogic.displayName(subscription.remarks, subscription.usageInfo?.title),
                                            style = TextStyle(fontSize = 16.6.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (subscription.url.isNotEmpty()) {
                                            Text(
                                                text = subscription.url,
                                                style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
                                                color = subColor(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .toggleable(
                                                value = subscription.enabled,
                                                role = Role.Switch,
                                                onValueChange = { checked ->
                                                    val updated = subscription.copy()
                                                    updated.enabled = checked
                                                    viewModel.update(subCache.guid, updated)
                                                },
                                            )
                                            .padding(4.dp)
                                    ) {
                                        AnfimSwitch(subscription.enabled)
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val usageInfo = subscription.usageInfo
                                    if (usageInfo != null) {
                                        val totalText = if (usageInfo.total > 0L) {
                                            usageInfo.total.toTrafficString()
                                        } else {
                                            stringResource(R.string.sub_info_unlimited)
                                        }
                                        Text(
                                            text = stringResource(R.string.sub_info_traffic, usageInfo.used.toTrafficString(), totalText),
                                            style = TextStyle(fontSize = 12.sp),
                                            color = subColor(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    Text(
                                        text = Utils.formatTimestamp(subscription.lastUpdated),
                                        style = TextStyle(fontSize = 12.sp),
                                        color = faintColor(),
                                        maxLines = 1,
                                    )
                                }

                                Row(
                                    modifier = Modifier.padding(top = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (subscription.url.isNotEmpty()) {
                                        SubAction(
                                            iconPath = AnfimIcons.REFRESH,
                                            description = stringResource(R.string.title_sub_update),
                                            onClick = {
                                                pendingUpdateSubId = subCache.guid
                                                showUpdateDialog = true
                                            },
                                        )
                                        SubAction(
                                            iconPath = AnfimIcons.UP,
                                            description = stringResource(R.string.acc_share_subscription),
                                            onClick = { shareTarget = Pair(subCache.guid, subscription.url) },
                                        )
                                    }
                                    SubAction(
                                        iconPath = AnfimIcons.SLIDERS,
                                        description = stringResource(R.string.acc_edit),
                                        onClick = { onEditSub(subCache.guid) },
                                    )
                                    SubAction(
                                        iconPath = AnfimIcons.TRASH,
                                        description = stringResource(R.string.acc_delete),
                                        danger = true,
                                        onClick = {
                                            if (confirmRemove) removeTarget = SubscriptionDeleteTarget(subCache.guid, subscription.remarks)
                                            else onRemoveSub(subCache.guid)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (shareTarget != null) {
        val (_, url) = shareTarget!!
        SelectListDialog(
            options = SubscriptionShareAction.entries,
            optionText = { stringResource(it.labelRes) },
            onSelected = { action ->
                shareTarget = null
                when (action) {
                    SubscriptionShareAction.QRCode -> onShareQRCode(url)
                    SubscriptionShareAction.Clipboard -> onShareClipboard(url)
                }
            },
            onDismiss = { shareTarget = null }
        )
    }

    // QR Code Dialog
    if (qrCodeBitmap != null) {
        QRCodeDialog(
            bitmap = qrCodeBitmap,
            onDismiss = viewModel::dismissQRCode
        )
    }

    removeTarget?.let { target ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = target.name,
            onConfirm = {
                removeTarget = null
                onRemoveSub(target.guid)
            },
            onDismiss = { removeTarget = null }
        )
    }

    if (showUpdateDialog) {
        SubscriptionUpdateDialog(
            subId = pendingUpdateSubId,
            onLoadingStateChanged = { loading -> viewModel.setLoading(loading) },
            onUpdated = { viewModel.reload() },
            onDismiss = { showUpdateDialog = false }
        )
    }
}

/** A round button of a subscription card, or of the page's header. */
@Composable
internal fun SubAction(
    iconPath: String,
    description: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(wellColor())
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AnfimIcons.get(iconPath),
            contentDescription = description,
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp),
        )
    }
}
