package com.v2ray.ang.ui.mobile.servers

import com.v2ray.ang.ui.mobile.settings.SectionHeader
import androidx.compose.runtime.mutableFloatStateOf
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.compose.reorderableDragHandle
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.AnfimSheet
import com.v2ray.ang.ui.mobile.home.CardAction
import com.v2ray.ang.ui.mobile.home.HomeData
import com.v2ray.ang.ui.mobile.home.HomeLogic
import com.v2ray.ang.ui.mobile.home.HomeServer
import com.v2ray.ang.ui.mobile.home.HomeSubscription
import com.v2ray.ang.ui.mobile.home.innerShape
import com.v2ray.ang.ui.mobile.home.META_STYLE
import com.v2ray.ang.ui.mobile.home.RefreshAction
import com.v2ray.ang.ui.mobile.home.RefreshEffect
import com.v2ray.ang.ui.mobile.home.RefreshPhase
import com.v2ray.ang.ui.mobile.home.RowLine
import com.v2ray.ang.ui.mobile.home.ServerRow
import com.v2ray.ang.ui.mobile.home.ServerTile
import com.v2ray.ang.ui.mobile.home.SettleEasing
import com.v2ray.ang.ui.mobile.home.SheetGroup
import com.v2ray.ang.ui.mobile.home.SheetItem
import com.v2ray.ang.ui.mobile.home.SubscriptionRefresh
import com.v2ray.ang.ui.mobile.home.anfimCardSlice
import com.v2ray.ang.ui.mobile.home.cardColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.wellColor
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.component.MainMoreMenuAction
import com.v2ray.ang.ui.mobile.main.component.ServerGroupUiState
import com.v2ray.ang.ui.mobile.main.component.ServerRowUiModel
import kotlinx.coroutines.flow.StateFlow
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import kotlin.math.abs

/** Everything the servers screen draws. */
internal data class ServersScreenState(
    val groups: List<GroupMapItem>,
    /** Empty for the tab with every group. */
    val selectedGroupId: String,
    val data: HomeData?,
    val isRunning: Boolean,
    val selectedGuid: String?,
    val searchQuery: String,
    val chip: ServerChip,
    val favorites: Set<String>,
    val sort: ServerSort,
    val doubleColumn: Boolean,
    val locateTarget: LocateTarget?,
    /** Servers of the running test; empty when nothing is being tested. */
    val testingGuids: Set<String>,
    val liveDelays: Map<String, Long>,
    val refresh: SubscriptionRefresh?,
)

/** What the screen asks for beyond the actions of the main screen. */
internal class ServersCallbacks(
    val onAction: (MainAction) -> Unit,
    val onChip: (ServerChip) -> Unit,
    val onTestAll: () -> Unit,
    val onTestSection: (sectionId: String) -> Unit,
    val onUpdateAll: () -> Unit,
    val onMoreAction: (MainMoreMenuAction) -> Unit,
    val onSubscriptionMenu: (HomeSubscription) -> Unit,
    val onServerMenu: (guid: String, profile: ProfileItem) -> Unit,
    val onAdd: () -> Unit,
)

private enum class EmptyReason { NO_FAVORITES, NOTHING_FOUND, NO_SERVERS }

/** One item of the list: the controls above it, then the cards slice by slice. */
private sealed interface ListItem {
    val key: String

    data object Header : ListItem {
        override val key = "header"
    }

    data object Search : ListItem {
        override val key = "search"
    }

    data object Tabs : ListItem {
        override val key = "tabs"
    }

    data object Chips : ListItem {
        override val key = "chips"
    }

    data class Card(
        val id: String,
        val title: String,
        val subscription: HomeSubscription?,
        val count: Int,
        val folded: Boolean,
        val testing: Boolean,
        /** How far the card is open: 1 is open, 0 is folded, and in between it is moving. */
        val fold: Float = 1f,
    ) : ListItem {
        override val key = "g:$id"
    }

    data class Server(
        val sectionId: String,
        val server: HomeServer,
        val profile: ProfileItem,
        val index: Int,
        val followsSelected: Boolean,
        val last: Boolean,
        val fold: Float = 1f,
    ) : ListItem {
        override val key = "$SERVER_KEY${server.guid}"
    }

    data class More(val sectionId: String, val step: Int, val rest: Int, val fold: Float = 1f) : ListItem {
        override val key = "m:$sectionId"
    }

    data class Empty(val reason: EmptyReason) : ListItem {
        override val key = "empty"
    }
}

private const val SERVER_KEY = "r:"

private fun ServerRowUiModel.favoriteKey(): String =
    ServersLogic.favoriteKey(profile.subscriptionId, profile.remarks)

@Composable
internal fun ServersScreen(
    state: ServersScreenState,
    groupState: (groupId: String) -> StateFlow<ServerGroupUiState>,
    callbacks: ServersCallbacks,
    bottomPadding: PaddingValues,
) {
    val selectedGroupId = state.selectedGroupId
    // A new tab must never show the rows of the previous one, so the collector starts over.
    val group = key(selectedGroupId) {
        val flow = remember { groupState(selectedGroupId) }
        flow.collectAsStateWithLifecycle().value
    }
    var folded by rememberSaveable { mutableStateOf(listOf<String>()) }
    // How many rows each card was asked to show.
    var requested by rememberSaveable { mutableStateOf(hashMapOf<String, Int>()) }
    var showMenu by rememberSaveable { mutableStateOf(false) }

    val sections = remember(group.rows, selectedGroupId, state.groups, state.data, group.isFiltered) {
        val rows = group.rows.distinctBy { it.guid }
        when {
            selectedGroupId.isEmpty() -> ServersLogic.sections(rows, state.groups.map { it.id }.filter { it.isNotEmpty() }) {
                it.profile.subscriptionId.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID }
            }

            // An empty subscription keeps its card, so it can still be updated.
            rows.isNotEmpty() || (!group.isFiltered && state.data?.subscriptions?.any { it.id == selectedGroupId } == true) ->
                listOf(ServerSection(selectedGroupId, rows))

            else -> emptyList()
        }
    }

    // Servers rise as soon as they have answered. Those still waiting stay below the answered
    // ones, in their old order, and those that failed sink to the bottom. During a test the order
    // is gathered a few times a second, so a rush of answers moves the rows in waves rather than
    // with every single result.
    val testRunning = state.testingGuids.isNotEmpty()
    val bulkTest = state.testingGuids.size > 3
    val places = remember { PlaceMemory() }
    val currentOrder: Map<String, Long> = group.rows.associate { row ->
        val pending = bulkTest && row.guid in state.testingGuids && row.guid !in state.liveDelays
        row.guid to if (pending) {
            // A row that is still waiting stays where it stood before the test began.
            PENDING_RANK_BASE + (places.settled[row.guid] ?: PENDING_UNKNOWN_RANK).toLong()
        } else {
            state.liveDelays[row.guid] ?: row.testDelayMillis
        }
    }
    val latestOrder by rememberUpdatedState(currentOrder)
    val wave = remember(testRunning) { mutableStateOf(currentOrder) }
    LaunchedEffect(testRunning) {
        if (testRunning) {
            while (true) {
                delay(WAVE_MILLIS)
                wave.value = latestOrder
            }
        }
    }
    val orderDelays: Map<String, Long> = if (testRunning) wave.value else currentOrder

    // A card opens and folds by its rows growing and shrinking, so what is below it follows smoothly.
    val openness: Map<String, Float> = sections.associate { section ->
        val folding = section.id in folded && state.searchQuery.isEmpty()
        section.id to key(section.id) {
            animateFloatAsState(
                targetValue = if (folding) 0f else 1f,
                animationSpec = tween(360, easing = SettleEasing),
                label = "card-open",
            ).value
        }
    }
    val cardsMoving = openness.values.any { it > 0.001f && it < 0.999f }

    val newRanks = HashMap<String, Int>()
    val items = buildList<ListItem> {
        add(ListItem.Header)
        add(ListItem.Search)
        if (state.groups.size > 1) add(ListItem.Tabs)
        add(ListItem.Chips)
        sections.forEach { section ->
            val subscription = state.data?.subscriptions?.firstOrNull { it.id == section.id }
            val title = subscription?.name
                ?: state.groups.firstOrNull { it.id == section.id }?.remarks
                ?: stringResource(R.string.anfim_tab_servers)
            // A search shows its results even in a folded card.
            val isFolded = section.id in folded && state.searchQuery.isEmpty()
            add(
                ListItem.Card(
                    id = section.id,
                    title = title,
                    subscription = subscription,
                    count = section.items.size,
                    folded = isFolded,
                    testing = section.items.any { it.guid in state.testingGuids },
                    fold = openness.getValue(section.id),
                )
            )
            val open = openness.getValue(section.id)
            if (open > 0.001f) {
                val ordered = ServersLogic.ordered(
                    items = section.items,
                    sort = state.sort,
                    isFavorite = { it.favoriteKey() in state.favorites },
                    delayMillis = { orderDelays[it.guid] ?: state.liveDelays[it.guid] ?: it.testDelayMillis },
                    name = { HomeLogic.nameWithoutFlag(it.remarks) },
                )
                ordered.forEachIndexed { rank, row -> newRanks[row.guid] = rank }
                val shown = ServersLogic.shownCount(ordered.size, requested[section.id])
                val rest = ordered.size - shown
                ordered.take(shown).forEachIndexed { index, row ->
                    add(
                        ListItem.Server(
                            sectionId = section.id,
                            server = HomeServer(
                                guid = row.guid,
                                name = HomeLogic.nameWithoutFlag(row.remarks),
                                flag = HomeLogic.leadingFlag(row.remarks),
                                protocol = row.protocolLabel,
                                delayMillis = state.liveDelays[row.guid] ?: row.testDelayMillis,
                                favorite = row.favoriteKey() in state.favorites,
                            ),
                            profile = row.profile,
                            index = index,
                            followsSelected = index > 0 && ordered[index - 1].guid == state.selectedGuid,
                            last = rest == 0 && index == shown - 1,
                            fold = open,
                        )
                    )
                }
                if (rest > 0) add(ListItem.More(section.id, ServersLogic.nextStep(rest), rest, open))
            }
        }
        if (group.rows.isEmpty() && state.data != null) {
            val expected = if (selectedGroupId.isEmpty()) state.data.totalServers
            else state.data.subscriptions.firstOrNull { it.id == selectedGroupId }?.serverCount ?: 0
            when {
                group.isFiltered && state.chip == ServerChip.Favorites && state.searchQuery.isEmpty() ->
                    add(ListItem.Empty(EmptyReason.NO_FAVORITES))

                group.isFiltered -> add(ListItem.Empty(EmptyReason.NOTHING_FOUND))
                // Otherwise the rows are simply not loaded yet.
                expected == 0 -> add(ListItem.Empty(EmptyReason.NO_SERVERS))
            }
        }
    }

    // A protocol that the new group does not have would leave an empty list behind.
    LaunchedEffect(group.protocols, state.chip) {
        val chip = state.chip
        if (chip is ServerChip.Protocol && group.protocols.isNotEmpty() && chip.name !in group.protocols) {
            callbacks.onChip(ServerChip.All)
        }
    }

    val gridState = rememberLazyGridState()
    val target = state.locateTarget
    LaunchedEffect(target, items) {
        if (target == null || target.groupId != selectedGroupId) return@LaunchedEffect
        val section = sections.firstOrNull { section -> section.items.any { it.guid == target.serverGuid } }
            ?: return@LaunchedEffect
        if (section.id in folded) {
            folded = folded - section.id
            return@LaunchedEffect
        }
        val index = items.indexOfFirst { it.key == SERVER_KEY + target.serverGuid }
        if (index < 0) {
            requested = HashMap(requested).apply { put(section.id, section.items.size) }
            return@LaunchedEffect
        }
        gridState.scrollToItem(index, -gridState.layoutInfo.viewportSize.height / 3)
        callbacks.onAction(MainAction.LocateHandled(target))
    }

    // The new list slides in from the side the user went to.
    val groupIds = state.groups.map { it.id }
    val slide = remember { Animatable(1f) }
    var slidGroup by rememberSaveable { mutableStateOf(selectedGroupId) }
    var direction by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedGroupId) {
        if (selectedGroupId == slidGroup) {
            slide.snapTo(1f)
            return@LaunchedEffect
        }
        direction = if (groupIds.indexOf(selectedGroupId) > groupIds.indexOf(slidGroup)) 1 else -1
        slide.snapTo(0f)
        slidGroup = selectedGroupId
        slide.animateTo(1f, tween(380, easing = SettleEasing))
    }
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val sliding = Modifier.graphicsLayer {
        val progress = if (selectedGroupId != slidGroup) 0f else slide.value
        alpha = progress
        translationX = (1f - progress) * 34.dp.toPx() * direction * sign
    }

    // Rows that rank differently after a test are carried to their new places.
    val rowsFly = state.sort == ServerSort.PING && state.searchQuery.isEmpty() && !state.doubleColumn

    // Where each server stood before the order last changed: a row that has come into view from
    // somewhere else flies in from there. A change of group or filter is not a flight.
    val scopeKey = "$selectedGroupId|${state.chip}"
    if (places.scope != scopeKey) {
        places.scope = scopeKey
        places.calmUntil = SystemClock.uptimeMillis() + 700L
        places.before = emptyMap()
        places.current = newRanks
    } else if (newRanks != places.current) {
        places.before = places.current
        places.current = newRanks
        places.changedAt = SystemClock.uptimeMillis()
    }
    if (!testRunning) places.settled = newRanks

    val latestState by rememberUpdatedState(state)
    val latestGroup by rememberUpdatedState(group)
    val canReorder = group.canReorder(selectedGroupId, state.searchQuery) && state.sort == ServerSort.SUBSCRIPTION
    val reorderState = rememberReorderableLazyGridState(gridState) { from, to ->
        val moved = (from.key as? String)?.takeIf { it.startsWith(SERVER_KEY) }?.removePrefix(SERVER_KEY)
        val over = (to.key as? String)?.takeIf { it.startsWith(SERVER_KEY) }?.removePrefix(SERVER_KEY)
        if (moved != null && over != null) {
            fun isFavorite(guid: String) =
                latestGroup.rows.any { it.guid == guid && it.favoriteKey() in latestState.favorites }
            // Favorites are shown first, so a move across that border would not be visible.
            if (isFavorite(moved) == isFavorite(over)) {
                callbacks.onAction(MainAction.MoveServer(latestState.selectedGroupId, moved, over))
            }
        }
    }

    val columns = if (state.doubleColumn) 2 else 1
    AnfimBackground(connected = state.isRunning) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .pointerInput(groupIds, selectedGroupId, sign) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (abs(total) > 72.dp.toPx()) {
                                val step = if (total * sign < 0f) 1 else -1
                                val next = groupIds.getOrNull(groupIds.indexOf(selectedGroupId) + step)
                                if (next != null) callbacks.onAction(MainAction.SelectGroup(next))
                            }
                        },
                    ) { _, amount -> total += amount }
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 14.dp,
                    end = 16.dp,
                    bottom = bottomPadding.calculateBottomPadding() + 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = items,
                    key = { it.key },
                    span = { item -> GridItemSpan(if (item is ListItem.Server) 1 else maxLineSpan) },
                    contentType = { it::class },
                ) { item ->
                    // While a card opens or folds its rows change size every frame, and the rows that
                    // carry themselves must not be moved a second time by the list.
                    val placement = when {
                        cardsMoving -> null
                        item is ListItem.Server && rowsFly -> null
                        else -> spring(
                            dampingRatio = 0.86f,
                            stiffness = 170f,
                            visibilityThreshold = IntOffset.VisibilityThreshold,
                        )
                    }
                    val animated = Modifier.animateItem(
                        // New rows wait a moment, so the card has begun to open under them.
                        fadeInSpec = tween(300, delayMillis = 80, easing = SettleEasing),
                        fadeOutSpec = tween(140),
                        placementSpec = placement,
                    )
                    when (item) {
                        ListItem.Header -> Header(state, callbacks, onMenu = { showMenu = true })

                        ListItem.Search -> ServersSearch(state.searchQuery) {
                            requested = hashMapOf()
                            callbacks.onAction(MainAction.Search(it))
                        }

                        ListItem.Tabs -> GroupTabs(
                            choices = state.groups.map {
                                MarkedChoice(it.id, if (it.id.isEmpty()) stringResource(R.string.anfim_all_groups) else it.remarks)
                            },
                            selected = selectedGroupId,
                        ) { callbacks.onAction(MainAction.SelectGroup(it)) }

                        ListItem.Chips -> FilterChips(
                            choices = buildList<MarkedChoice<ServerChip>> {
                                add(MarkedChoice(ServerChip.All, stringResource(R.string.anfim_filter_all)))
                                add(
                                    MarkedChoice(
                                        ServerChip.Favorites,
                                        stringResource(R.string.anfim_favorites),
                                        AnfimIcons.STAR,
                                    )
                                )
                                group.protocols.forEach { add(MarkedChoice(ServerChip.Protocol(it), it)) }
                            },
                            selected = state.chip,
                            onSelect = callbacks.onChip,
                        )

                        is ListItem.Card -> Box(animated) {
                            CardHeader(
                                card = item,
                                refresh = state.refresh?.takeIf { it.subscriptionId == item.id }?.phase,
                                closed = if (state.doubleColumn || item.count == 0) 1f else 1f - item.fold,
                                modifier = sliding,
                                onToggle = {
                                    folded = if (item.id in folded) folded - item.id else folded + item.id
                                },
                                callbacks = callbacks,
                            )
                        }

                        is ListItem.Server -> {
                            val selected = item.server.guid == state.selectedGuid
                            val testing = item.server.guid in state.testingGuids && item.server.guid !in state.liveDelays
                            val phase = state.refresh?.takeIf { it.subscriptionId == item.sectionId }?.phase
                            val select = { callbacks.onAction(MainAction.SelectServer(item.server.guid)) }
                            val menu = { callbacks.onServerMenu(item.server.guid, item.profile) }
                            val row: @Composable (Modifier) -> Unit = { handle ->
                                val foldMod = Modifier.foldedBy(item.fold)
                                if (state.doubleColumn) {
                                    Box(
                                        handle
                                            .then(foldMod)
                                            .then(sliding)
                                            .padding(top = 8.dp)
                                    ) {
                                        RefreshEffect(phase, item.index) {
                                            ServerTile(item.server, selected, testing, select, menu)
                                        }
                                    }
                                } else {
                                    Column(
                                        foldMod
                                            .then(
                                                Modifier.flying(
                                                    rank = item.index,
                                                    fromRank = places.recentRankOf(item.server.guid),
                                                    enabled = rowsFly && places.calm(),
                                                    places = places,
                                                )
                                            )
                                            .then(sliding)
                                            .anfimCardSlice(first = false, last = item.last)
                                            .then(handle)
                                    ) {
                                        // The outline of the selected row replaces the lines on both of its sides.
                                        if (!selected && !item.followsSelected) RowLine(inset = item.index > 0)
                                        RefreshEffect(phase, item.index) {
                                            ServerRow(item.server, selected, testing, select, menu)
                                        }
                                    }
                                }
                            }
                            if (canReorder) {
                                ReorderableItem(reorderState, key = item.key) { dragging ->
                                    val lifted = if (dragging && !state.doubleColumn) {
                                        Modifier.background(cardColor().copy(alpha = 1f), innerShape())
                                    } else Modifier
                                    row(reorderableDragHandle().then(lifted))
                                }
                            } else {
                                Box(animated) { row(Modifier) }
                            }
                        }

                        is ListItem.More -> Box(animated) {
                            ShowMore(item, state.doubleColumn, sliding.foldedBy(item.fold)) {
                                requested = HashMap(requested).apply {
                                    put(item.sectionId, (this[item.sectionId] ?: ServersLogic.PAGE_SIZE) + item.step)
                                }
                            }
                        }

                        is ListItem.Empty -> Box(animated) {
                            EmptyList(item.reason, sliding) {
                                if (item.reason == EmptyReason.NO_SERVERS) {
                                    callbacks.onAdd()
                                } else {
                                    callbacks.onAction(MainAction.Search(""))
                                    callbacks.onChip(ServerChip.All)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMenu) {
        val ids = sections.map { it.id }
        val allFolded = ids.isNotEmpty() && folded.containsAll(ids)
        ServersMenu(
            allFolded = allFolded,
            onFoldAll = { folded = if (allFolded) emptyList() else ids },
            onAction = callbacks.onMoreAction,
            onDismiss = { showMenu = false },
        )
    }
}

@Composable
private fun Header(state: ServersScreenState, callbacks: ServersCallbacks, onMenu: () -> Unit) {
    val subscriptions = state.data?.subscriptions.orEmpty()
    val refresh = state.refresh?.phase
    val groupCount = state.groups.count { it.id.isNotEmpty() }
    val serverCount = state.data?.totalServers ?: 0
    val status = when {
        state.testingGuids.isNotEmpty() -> HeaderStatus.Testing(
            done = state.testingGuids.count { it in state.liveDelays },
            total = state.testingGuids.size,
        )

        refresh != null -> HeaderStatus.Updating(
            stringResource(if (refresh == RefreshPhase.LOADING) R.string.anfim_updating else R.string.anfim_updated)
        )

        else -> HeaderStatus.Idle(
            stringResource(
                R.string.anfim_joined,
                pluralStringResource(R.plurals.anfim_server_count, serverCount, serverCount),
                pluralStringResource(R.plurals.anfim_group_count, groupCount, groupCount),
            )
        )
    }
    ServersHeader(
        status = status,
        refresh = refresh,
        onUpdate = {
            val updatable = subscriptions.filter { it.canUpdate }
            val one = updatable.firstOrNull { it.id == state.selectedGroupId } ?: updatable.singleOrNull()
            if (one != null) callbacks.onAction(MainAction.UpdateGroupSubscription(one.id))
            else callbacks.onUpdateAll()
        },
        onTest = callbacks.onTestAll,
        onStop = { callbacks.onAction(MainAction.CancelTesting) },
        onMenu = onMenu,
        onAdd = callbacks.onAdd,
    )
}

@Composable
private fun CardHeader(
    card: ListItem.Card,
    refresh: RefreshPhase?,
    /** How far the lower corners are rounded: 1 when nothing of the card follows, 0 when rows do. */
    closed: Float,
    modifier: Modifier,
    onToggle: () -> Unit,
    callbacks: ServersCallbacks,
) {
    val arrow by animateFloatAsState(
        targetValue = if (card.folded) -90f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 240f),
        label = "arrow",
    )
    val toggleLabel = stringResource(if (card.folded) R.string.anfim_expand else R.string.anfim_collapse)
    Row(
        modifier = modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .anfimCardSlice(first = true, closed = { closed })
            .heightIn(min = 60.dp)
            .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(innerShape())
                .clickable(onClickLabel = toggleLabel, onClick = onToggle)
                .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
                contentDescription = null,
                tint = subColor(),
                modifier = Modifier
                    .size(18.dp)
                    .rotate(arrow),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = card.title,
                    style = TextStyle(fontSize = 16.6.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val count = pluralStringResource(R.plurals.anfim_server_count, card.count, card.count)
                val usage = card.subscription?.usage?.takeIf { it.total > 0L }
                Text(
                    text = if (usage == null) count else stringResource(
                        R.string.anfim_joined,
                        count,
                        stringResource(R.string.anfim_usage, usage.used.toTrafficString(), usage.total.toTrafficString()),
                    ),
                    style = META_STYLE,
                    color = subColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val subscription = card.subscription
        if (subscription?.canUpdate == true) {
            RefreshAction(refresh) { callbacks.onAction(MainAction.UpdateGroupSubscription(card.id)) }
        }
        if (card.testing) {
            CardAction(AnfimIcons.CLOSE, R.string.anfim_stop_test) { callbacks.onAction(MainAction.CancelTesting) }
        } else {
            CardAction(AnfimIcons.GAUGE, R.string.anfim_test_sub) { callbacks.onTestSection(card.id) }
        }
        if (subscription != null) {
            CardAction(AnfimIcons.MORE, R.string.anfim_sub_settings, stroke = 3f) {
                callbacks.onSubscriptionMenu(subscription)
            }
        }
    }
}

@Composable
private fun ShowMore(item: ListItem.More, doubleColumn: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .padding(top = if (doubleColumn) 8.dp else 0.dp)
            .fillMaxWidth()
            .anfimCardSlice(first = doubleColumn, last = true)
    ) {
        if (!doubleColumn) RowLine(inset = false)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.anfim_show_more, item.step, item.rest),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun EmptyList(reason: EmptyReason, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                when (reason) {
                    EmptyReason.NO_FAVORITES -> R.string.anfim_no_favorites
                    EmptyReason.NOTHING_FOUND -> R.string.anfim_nothing_found
                    EmptyReason.NO_SERVERS -> R.string.anfim_no_servers
                }
            ),
            style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
            color = subColor(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .clip(CircleShape)
                .background(wellColor())
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(
                    if (reason == EmptyReason.NO_SERVERS) R.string.anfim_add else R.string.anfim_show_all
                ),
                style = TextStyle(fontSize = 14.4.sp, fontWeight = FontWeight.SemiBold),
                color = if (reason == EmptyReason.NO_SERVERS) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** The "⋯" menu of the header: everything that works on the servers shown. */
@Composable
private fun ServersMenu(
    allFolded: Boolean,
    onFoldAll: () -> Unit,
    onAction: (MainMoreMenuAction) -> Unit,
    onDismiss: () -> Unit,
) {
    @Composable
    fun row(action: MainMoreMenuAction, iconPath: String, danger: Boolean = false) =
        SheetItem(iconPath, stringResource(action.labelRes), danger) { onAction(action) }

    val first = listOf(
        row(MainMoreMenuAction.TestAll, AnfimIcons.GAUGE),
        row(MainMoreMenuAction.TestAllRealPing, AnfimIcons.PULSE),
        row(MainMoreMenuAction.SortByTestResults, AnfimIcons.SLIDERS),
    )
    val second = listOf(
        row(MainMoreMenuAction.LocateSelected, AnfimIcons.SEARCH),
        SheetItem(
            AnfimIcons.FOLD,
            stringResource(if (allFolded) R.string.anfim_unfold_all else R.string.anfim_fold_all),
            onClick = onFoldAll,
        ),
        row(MainMoreMenuAction.UpdateSubscriptions, AnfimIcons.REFRESH),
        row(MainMoreMenuAction.RestartService, AnfimIcons.POWER),
        row(MainMoreMenuAction.ExportAll, AnfimIcons.UP),
    )
    val destructive = listOf(
        row(MainMoreMenuAction.DeleteDuplicate, AnfimIcons.TRASH, danger = true),
        row(MainMoreMenuAction.DeleteInvalid, AnfimIcons.TRASH, danger = true),
        row(MainMoreMenuAction.DeleteAll, AnfimIcons.TRASH, danger = true),
    )
    AnfimSheet(title = stringResource(R.string.anfim_tab_servers), onDismiss = onDismiss) { close ->
        SectionHeader(stringResource(R.string.anfim_menu_test))
        SheetGroup(first) { close(it.onClick) }
        SectionHeader(stringResource(R.string.anfim_menu_list))
        SheetGroup(second) { close(it.onClick) }
        SectionHeader(stringResource(R.string.anfim_menu_delete))
        SheetGroup(destructive) { close(it.onClick) }
    }
}

/**
 * A row that takes part in a card opening or folding: it is as tall, and as faint, as the card
 * is open. A card that is wholly open adds nothing.
 */
private fun Modifier.foldedBy(fold: Float): Modifier =
    if (fold >= 0.999f) this
    else this
        .clipToBounds()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val height = (placeable.height * fold.coerceIn(0f, 1f)).roundToInt()
            layout(placeable.width, height) { placeable.placeRelative(0, 0) }
        }
        .graphicsLayer { alpha = fold.coerceIn(0f, 1f) }

/** Where servers stood before the order last changed, and how tall a row is. */
private class PlaceMemory {
    var scope = ""
    var current: Map<String, Int> = emptyMap()
    var before: Map<String, Int> = emptyMap()
    var changedAt = 0L
    var calmUntil = 0L

    /** The ranks of the last time no test was running: what a waiting row keeps during a test. */
    var settled: Map<String, Int> = emptyMap()
    var pitch = 150f

    /** Where a row stood just before the order changed, if that was a moment ago. */
    fun recentRankOf(guid: String): Int? =
        if (SystemClock.uptimeMillis() - changedAt < RECENT_CHANGE_MILLIS) before[guid] else null

    fun calm(): Boolean = SystemClock.uptimeMillis() >= calmUntil
}

private class Flight(var rank: Int) {
    var pitch = 0f
    var pending by mutableFloatStateOf(0f)
}

private const val FLIGHT_LIMIT = 1800f
private const val FLIGHT_STAGGER_MILLIS = 26L
private const val FLIGHT_STAGGER_LIMIT_MILLIS = 420L
private const val RECENT_CHANGE_MILLIS = 1500L

/**
 * When a row's rank changes it is carried from its old place to its new one instead of jumping.
 * A row that comes into view from elsewhere starts from its old rank, so one that rose from far
 * below flies up from the edge of the screen. Rows set off one after another, the highest first,
 * and those that rise lift a little as they go. The list itself is not asked to move them.
 */
@Composable
private fun Modifier.flying(rank: Int, fromRank: Int?, enabled: Boolean, places: PlaceMemory): Modifier {
    val flight = remember { Flight(if (enabled && fromRank != null) fromRank else rank) }
    val offset = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    if (enabled && rank != flight.rank) {
        // Starts where the row was: as many rows away as its rank has changed.
        val pitch = if (flight.pitch > 0f) flight.pitch else places.pitch
        flight.pending = ((flight.rank - rank) * pitch).coerceIn(-FLIGHT_LIMIT, FLIGHT_LIMIT)
    }
    flight.rank = rank
    LaunchedEffect(rank) {
        val start = flight.pending + offset.value
        val rises = start > 0f
        flight.pending = 0f
        if (start != 0f) {
            offset.snapTo(start)
            lift.snapTo(if (rises) 1f else 0f)
            delay((rank * FLIGHT_STAGGER_MILLIS).coerceAtMost(FLIGHT_STAGGER_LIMIT_MILLIS))
            launch { lift.animateTo(0f, tween(720, easing = SettleEasing)) }
            offset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 90f))
        }
    }
    return this
        .onSizeChanged { size ->
            flight.pitch = size.height.toFloat()
            places.pitch = size.height.toFloat()
        }
        .graphicsLayer {
            translationY = offset.value + flight.pending
            val scale = 1f + 0.03f * lift.value
            scaleX = scale
            scaleY = scale
        }
}

// Rows that wait for their answer rank after every answered one; the base keeps them apart.
private const val PENDING_RANK_BASE = 1_000_000L
private const val PENDING_UNKNOWN_RANK = 100_000

/** How often the order is gathered while a test runs. */
private const val WAVE_MILLIS = 380L
