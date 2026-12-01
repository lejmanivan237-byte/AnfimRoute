package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.SettleEasing
import com.v2ray.ang.ui.mobile.home.SheetGroup
import com.v2ray.ang.ui.mobile.home.SheetItem
import com.v2ray.ang.ui.mobile.main.MainAction

/** Manual profile types in the order of the "add manually" page: plain protocols, then the combined ones. */
internal fun manualImportActions(): List<ImportMenuAction> =
    ImportMenuAction.entries
        .filter { it.action is MainAction.ImportManually }
        .sortedBy { it == ImportMenuAction.PolicyGroup || it == ImportMenuAction.ProxyChain }

/** What the "+" button offers. Manual profile types are a second page of the same sheet. */
@Composable
internal fun AddSheet(
    onAction: (MainAction) -> Unit,
    onAddByLink: () -> Unit,
    onDismiss: () -> Unit,
) {
    var manual by rememberSaveable { mutableStateOf(false) }
    val rootTitle = stringResource(R.string.anfim_add)
    val manualTitle = stringResource(R.string.anfim_add_manually)
    AnfimSheet(
        title = if (manual) manualTitle else rootTitle,
        onDismiss = onDismiss,
        onBack = if (manual) ({ manual = false }) else null,
    ) { close ->
        AnimatedContent(
            targetState = manual,
            transitionSpec = {
                val direction = if (targetState) 1 else -1
                (slideInHorizontally(tween(320, easing = SettleEasing)) { direction * it / 4 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(200)) { -direction * it / 4 } + fadeOut(tween(140)))
            },
            label = "add-page",
        ) { page ->
            Column {
                if (page) {
                    SheetGroup(
                        manualImportActions().map { item ->
                            SheetItem(AnfimIcons.SERVER, stringResource(item.labelRes)) { onAction(item.action) }
                        }
                    ) { close(it.onClick) }
                } else {
                    val root = listOf(
                        SheetItem(AnfimIcons.FILE, stringResource(ImportMenuAction.Clipboard.labelRes)) {
                            onAction(ImportMenuAction.Clipboard.action)
                        },
                        SheetItem(AnfimIcons.APPS, stringResource(ImportMenuAction.QRCode.labelRes)) {
                            onAction(ImportMenuAction.QRCode.action)
                        },
                        SheetItem(AnfimIcons.CLOUD, stringResource(R.string.anfim_add_by_link), onClick = onAddByLink),
                        SheetItem(AnfimIcons.FILE, stringResource(ImportMenuAction.LocalFile.labelRes)) {
                            onAction(ImportMenuAction.LocalFile.action)
                        },
                    )
                    val manually = SheetItem(AnfimIcons.SLIDERS, manualTitle) { manual = true }
                    SheetGroup(root + manually) { item ->
                        // The manual page opens inside this sheet; everything else closes it first.
                        if (item === manually) item.onClick() else close(item.onClick)
                    }
                }
            }
        }
    }
}

/** The menu of one server. */
@Composable
internal fun ServerSheet(
    guid: String,
    profile: ProfileItem,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAction: (MainAction) -> Unit,
    onRemove: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val actions = serverMenuActions(profile.configType.isComplexType(), includeManagementActions = true)
    // Editing leads the list; sharing follows and deleting sits apart.
    val (danger, regular) = actions.sortedBy { it != ServerMenuAction.Edit }
        .partition { it == ServerMenuAction.Delete }

    @Composable
    fun rows(list: List<ServerMenuAction>) = list.map { action ->
        SheetItem(action.iconPath, stringResource(action.labelRes), danger = action == ServerMenuAction.Delete) {
            action.dispatch(guid, profile, onAction, onRemove)
        }
    }

    val favoriteRow = SheetItem(
        AnfimIcons.STAR,
        stringResource(if (favorite) R.string.anfim_favorite_remove else R.string.anfim_favorite_add),
        onClick = onToggleFavorite,
    )

    AnfimSheet(title = profile.remarks, onDismiss = onDismiss) { close ->
        SheetGroup(listOf(favoriteRow)) { close(it.onClick) }
        SheetGroup(rows(regular)) { close(it.onClick) }
        SheetGroup(rows(danger)) { close(it.onClick) }
    }
}

private val ServerMenuAction.iconPath: String
    get() = when (this) {
        ServerMenuAction.ShareQRCode -> AnfimIcons.APPS
        ServerMenuAction.ShareClipboard -> AnfimIcons.FILE
        ServerMenuAction.ShareFullContent -> AnfimIcons.TEXT
        ServerMenuAction.Edit -> AnfimIcons.SLIDERS
        ServerMenuAction.Delete -> AnfimIcons.TRASH
    }

/** The menu of one subscription; the link rows need a subscription that has an address. */
@Composable
internal fun SubscriptionSheet(
    name: String,
    hasLink: Boolean,
    onEdit: () -> Unit,
    onCopyLink: () -> Unit,
    onShowQRCode: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val regular = buildList {
        add(SheetItem(AnfimIcons.SLIDERS, stringResource(R.string.anfim_edit_sub), onClick = onEdit))
        if (hasLink) {
            add(SheetItem(AnfimIcons.FILE, stringResource(R.string.anfim_copy_link), onClick = onCopyLink))
            add(SheetItem(AnfimIcons.APPS, stringResource(R.string.share_method_qrcode), onClick = onShowQRCode))
        }
    }
    val delete = SheetItem(AnfimIcons.TRASH, stringResource(R.string.anfim_delete_sub), danger = true, onClick = onDelete)
    AnfimSheet(title = name, onDismiss = onDismiss) { close ->
        SheetGroup(regular) { close(it.onClick) }
        SheetGroup(listOf(delete)) { close(it.onClick) }
    }
}
