package com.v2ray.ang.ui.mobile.server

import android.os.Bundle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.moveItem
import com.v2ray.ang.extension.toast
import com.v2ray.ang.extension.toastSuccess
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.reorderableDragHandle
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.faintColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import java.util.UUID
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

class ServerProxyChainActivity : BaseComponentActivity() {

    private val editGuid by lazy { intent.getStringExtra("guid").orEmpty() }
    private val isRunning by lazy {
        intent.getBooleanExtra("isRunning", false)
                && editGuid.isNotEmpty()
                && editGuid == MmkvManager.getSelectServer()
    }
    private val subscriptionId by lazy { intent.getStringExtra("subscriptionId") }

    private lateinit var allRemarks: List<String>
    private lateinit var initialRemarks: String
    private lateinit var initialMembers: List<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        allRemarks = SettingsManager.getProfileRemarks(
            excludeConfigTypes = setOf(
                EConfigType.CUSTOM,
                EConfigType.CUSTOM_OUTBOUND,
                EConfigType.POLICYGROUP,
                EConfigType.PROXYCHAIN,
            )
        )
        val config = MmkvManager.decodeServerConfig(editGuid)
        initialRemarks = config?.remarks ?: ""
        initialMembers = config?.proxyChainProfileList?.map { it.trim() }?.filter { it.isNotEmpty() } ?: listOf("", "")
    }

    @Composable
    override fun ScreenContent() {
        ProxyChainScreen(
            editGuid = editGuid,
            isRunning = isRunning,
            initialRemarks = initialRemarks,
            initialMembers = initialMembers,
            allRemarks = allRemarks,
            onBackClick = { finish() },
            onSave = { remarks, members -> saveServer(remarks, members) },
            onDelete = { deleteServer() }
        )
    }

    private fun saveServer(
        remarks: String,
        members: List<String>
    ): Boolean {
        if (remarks.isBlank()) {
            return false
        }

        val chainMembers = members
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (chainMembers.size != members.size) {
            toast(R.string.server_proxy_chain_members_unselected)
            return false
        }

        if (chainMembers.size < 2) {
            toast(R.string.server_proxy_chain_members_insufficient)
            return false
        }

        val invalidMembers = chainMembers.filter { member ->
            val entry = SettingsManager.getProfileEntryViaRemarks(member)
            entry == null || entry.profile.configType.isComplexType()
        }

        if (invalidMembers.isNotEmpty()) {
            toast(
                getString(
                    R.string.server_proxy_chain_members_invalid,
                    invalidMembers.joinToString(", ")
                )
            )
            return false
        }

        val config =
            MmkvManager.decodeServerConfig(editGuid)
                ?: ProfileItem.create(EConfigType.PROXYCHAIN)

        config.remarks = remarks.trim()
        config.proxyChainProfileList = chainMembers

        config.description =
            chainMembers.joinToString(" -> ")

        if (
            config.subscriptionId.isEmpty() &&
            !subscriptionId.isNullOrEmpty()
        ) {
            config.subscriptionId = subscriptionId.orEmpty()
        }

        val savedGuid = MmkvManager.encodeServerConfig(
            editGuid,
            config
        )

        toastSuccess(R.string.toast_success)

        ProfileEditorResult.run {
            finishSaved(
                guid = savedGuid,
                restartService = isRunning
            )
        }

        return true
    }

    private fun deleteServer(): Boolean {
        if (editGuid.isEmpty()) {
            return false
        }

        if (editGuid == MmkvManager.getSelectServer()) {
            toast(R.string.toast_action_not_allowed)
            return false
        }

        MmkvManager.removeServer(editGuid)

        ProfileEditorResult.run {
            finishDeleted(editGuid)
        }

        return true
    }
}

@Composable
fun ProxyChainScreen(
    editGuid: String,
    isRunning: Boolean,
    initialRemarks: String,
    initialMembers: List<String>,
    allRemarks: List<String>,
    onBackClick: () -> Unit,
    onSave: (String, List<String>) -> Boolean,
    onDelete: () -> Unit
) {
    var remarks by rememberSaveable { mutableStateOf(initialRemarks) }
    var isRemarksError by rememberSaveable { mutableStateOf(false) }
    var members by rememberSaveable { mutableStateOf(initialMembers) }
    var memberKeys by rememberSaveable { mutableStateOf(List(initialMembers.size) { UUID.randomUUID().toString() }) }
    var showProfileDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var memberToDeleteKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editingMemberKey by rememberSaveable { mutableStateOf<String?>(null) }
    val showDelete = editGuid.isNotEmpty() && !isRunning

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromIndex = memberKeys.indexOf(from.key)
        val toIndex = memberKeys.indexOf(to.key)
        if (fromIndex != -1 && toIndex != -1) {
            val reordered = members.toMutableList()
            val reorderedKeys = memberKeys.toMutableList()
            if (reordered.moveItem(fromIndex, toIndex)) {
                reorderedKeys.moveItem(fromIndex, toIndex)
                members = reordered
                memberKeys = reorderedKeys
            }
        }
    }

    var saveAttempt by remember { mutableIntStateOf(0) }
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cell = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()

    AnfimBackground(connected = false) {
        CompositionLocalProvider(LocalSaveAttempt provides saveAttempt) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .imePadding()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(bottom = navigationBottom + 24.dp)
            ) {
                item(key = "header") {
                    Box(cell) {
                        EditorHeader(
                            title = stringResource(R.string.anfim_title_chain),
                            onBack = onBackClick,
                            onDelete = if (showDelete) {
                                { showProfileDeleteConfirm = true }
                            } else {
                                null
                            },
                            onSave = {
                                isRemarksError = remarks.isBlank()
                                saveAttempt++
                                if (!isRemarksError) onSave(remarks, members)
                            }
                        )
                    }
                }

                item(key = "remarks_field") {
                    Box(cell) {
                        ServerCard {
                            ServerTextField(
                                label = stringResource(R.string.server_lab_remarks),
                                value = remarks,
                                onValueChange = { remarks = it },
                                isError = isRemarksError,
                                errorText = stringResource(R.string.anfim_error_name)
                            )
                        }
                    }
                }

                item(key = "members_title") {
                    Box(cell) {
                        FormHeader(stringResource(R.string.server_proxy_chain_members))
                    }
                }

                itemsIndexed(items = members, key = { index, _ -> memberKeys[index] }) { index, member ->
                    val memberKey = memberKeys[index]
                    ReorderableItem(reorderableState, key = memberKey) { isDragging ->
                        val lift by animateFloatAsState(if (isDragging) 1.03f else 1f, label = "lift")
                        Row(
                            modifier = cell
                                .padding(bottom = 8.dp)
                                .graphicsLayer {
                                    scaleX = lift
                                    scaleY = lift
                                }
                                .anfimCard()
                                .then(
                                    if (isDragging) {
                                        Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                    } else {
                                        Modifier
                                    }
                                )
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .then(with(this@ReorderableItem) { reorderableDragHandle() })
                                    .size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_menu_24dp),
                                    contentDescription = null,
                                    tint = faintColor(),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = member.ifBlank { stringResource(R.string.server_proxy_chain_member_unselected) },
                                style = TextStyle(fontSize = 15.5.sp, lineHeight = 21.sp),
                                color = if (member.isBlank()) faintColor() else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(role = Role.Button) { editingMemberKey = memberKey }
                                    .padding(horizontal = 6.dp, vertical = 14.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        if (member.isBlank()) {
                                            val (remainingMembers, remainingKeys) = withoutProxyChainMember(members, memberKeys, memberKey)
                                            members = remainingMembers
                                            memberKeys = remainingKeys
                                        } else {
                                            memberToDeleteKey = memberKey
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    AnfimIcons.get(AnfimIcons.CLOSE),
                                    contentDescription = stringResource(R.string.acc_remove),
                                    tint = subColor(),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "add_member") {
                    Box(
                        Modifier
                            .animateItem()
                            .then(cell)
                            .anfimCard()
                    ) {
                        SettingsRow(
                            title = stringResource(R.string.anfim_add_member),
                            iconPath = AnfimIcons.PLUS,
                            chevron = false,
                            onClick = {
                                members = members + ""
                                memberKeys = memberKeys + UUID.randomUUID().toString()
                            }
                        )
                    }
                }
            }
        }
    }

    if (showProfileDeleteConfirm) {
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_profile),
            itemName = initialRemarks,
            onConfirm = { showProfileDeleteConfirm = false; onDelete() },
            onDismiss = { showProfileDeleteConfirm = false }
        )
    }
    memberToDeleteKey?.let { memberKey ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_proxy_chain_member),
            itemName = members.getOrNull(memberKeys.indexOf(memberKey)).orEmpty(),
            onConfirm = {
                val (remainingMembers, remainingKeys) = withoutProxyChainMember(members, memberKeys, memberKey)
                members = remainingMembers
                memberKeys = remainingKeys
                memberToDeleteKey = null
            },
            onDismiss = { memberToDeleteKey = null }
        )
    }
    editingMemberKey?.let { memberKey ->
        val currentIndex = memberKeys.indexOf(memberKey)
        if (currentIndex != -1) {
            ServerPickerSheet(
                title = stringResource(R.string.server_proxy_chain_members),
                options = allRemarks,
                selected = members.getOrNull(currentIndex).orEmpty(),
                onPick = { selectedRemark ->
                    members = members.toMutableList().also { it[currentIndex] = selectedRemark }
                    editingMemberKey = null
                },
                onDismiss = { editingMemberKey = null }
            )
        }
    }
}
