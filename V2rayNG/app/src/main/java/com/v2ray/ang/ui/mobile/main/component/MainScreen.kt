package com.v2ray.ang.ui.mobile.main.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.vm.MainViewModel
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.settings.SettingsTab
import com.v2ray.ang.ui.mobile.home.ConnectionCheck
import com.v2ray.ang.ui.mobile.home.HomeSubscription
import com.v2ray.ang.ui.mobile.home.RefreshPhase
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.home.HomeScreen
import com.v2ray.ang.ui.mobile.home.HomeScreenState
import com.v2ray.ang.ui.mobile.home.WelcomeScreen
import com.v2ray.ang.ui.mobile.home.WelcomeState
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.mobile.servers.ServerChip
import com.v2ray.ang.ui.mobile.servers.ServersCallbacks
import com.v2ray.ang.ui.mobile.servers.ServersLogic
import com.v2ray.ang.ui.mobile.servers.ServersScreen
import com.v2ray.ang.ui.mobile.servers.ServersScreenState
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    val homeData by mainViewModel.homeData.collectAsStateWithLifecycle()
    val welcomeState by mainViewModel.welcomeState.collectAsStateWithLifecycle()
    val speed by mainViewModel.speed.collectAsStateWithLifecycle()
    val liveDelays by mainViewModel.liveDelays.collectAsStateWithLifecycle()
    val isSwitching by mainViewModel.isSwitching.collectAsStateWithLifecycle()
    val subscriptionRefresh by mainViewModel.subscriptionRefresh.collectAsStateWithLifecycle()
    val serverChip by mainViewModel.serverChip.collectAsStateWithLifecycle()
    val favorites by mainViewModel.favorites.collectAsStateWithLifecycle()
    val testingGuids by mainViewModel.testingGuids.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val tabStateHolder = rememberSaveableStateHolder()
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    // The first-launch screen opens by itself while there are no servers, or from the settings tab.
    var welcomeRequested by rememberSaveable { mutableStateOf(false) }
    var welcomeDismissed by rememberSaveable { mutableStateOf(false) }
    val hasNoServers = homeData?.totalServers == 0
    val showWelcome = welcomeRequested || welcomeState != WelcomeState.Idle || (hasNoServers && !welcomeDismissed)
    // Subscription whose test was started from its card on the home tab.
    var testedGroupId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }
    var showUpdateSubDialog by remember { mutableStateOf(false) }

    var shareTarget by remember { mutableStateOf<Pair<String, ProfileItem>?>(null) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var menuSubscription by remember { mutableStateOf<HomeSubscription?>(null) }
    var deleteSubscription by remember { mutableStateOf<HomeSubscription?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    // The empty default group gets no tab, the same way it gets no card on the home screen.
    val visibleGroups = remember(groups, homeData) {
        val known = homeData?.subscriptions?.mapTo(HashSet()) { it.id }
        if (known == null) groups else groups.filter { it.id.isEmpty() || it.id in known }
    }
    LaunchedEffect(visibleGroups, uiState.selectedGroupId) {
        val first = visibleGroups.firstOrNull() ?: return@LaunchedEffect
        if (visibleGroups.none { it.id == uiState.selectedGroupId }) {
            onAction(MainAction.SelectGroup(first.id))
        }
    }

    LaunchedEffect(uiState.dataRevision, uiState.selectedGuid, uiState.groups) {
        mainViewModel.refreshHome()
    }
    LifecycleResumeEffect(Unit) {
        mainViewModel.refreshHome()
        onPauseOrDispose {}
    }
    LaunchedEffect(uiState.isTesting) {
        if (!uiState.isTesting) testedGroupId = null
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) }
    )

    shareTarget?.let { (guid, profile) ->
        ServerSheet(
            guid = guid,
            profile = profile,
            favorite = ServersLogic.favoriteKey(profile.subscriptionId, profile.remarks) in favorites,
            onToggleFavorite = { mainViewModel.toggleFavorite(profile) },
            onAction = onAction,
            onRemove = removeServer,
            onDismiss = { shareTarget = null },
        )
    }
    menuSubscription?.let { subscription ->
        SubscriptionSheet(
            name = subscription.name,
            // Only subscriptions with an address can be updated, copied or shown as a code.
            hasLink = subscription.hasLink,
            onEdit = { onAction(MainAction.EditSubscription(subscription.id)) },
            onCopyLink = { mainViewModel.copySubscriptionLink(subscription.id) },
            onShowQRCode = { mainViewModel.showSubscriptionQRCode(subscription.id) },
            onDelete = { deleteSubscription = subscription },
            onDismiss = { menuSubscription = null },
        )
    }
    deleteSubscription?.let { subscription ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = subscription.name,
            onConfirm = {
                deleteSubscription = null
                mainViewModel.deleteSubscription(subscription.id)
            },
            onDismiss = { deleteSubscription = null },
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }

    if (showUpdateSubDialog) {
        SubscriptionUpdateDialog(
            subId = uiState.selectedGroupId,
            onLoadingStateChanged = { loading -> mainViewModel.setLoading(loading) },
            onUpdated = { onAction(MainAction.RefreshGroups) },
            onDismiss = { showUpdateSubDialog = false }
        )
    }

    val bottomSpace = NavBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val serversCallbacks = ServersCallbacks(
        onAction = onAction,
        onChip = mainViewModel::selectServerChip,
        onTestAll = { mainViewModel.testAllRealPing() },
        onTestSection = mainViewModel::testSection,
        onUpdateAll = { showUpdateSubDialog = true },
        onMoreAction = { action ->
            when (action) {
                MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
                MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                MainMoreMenuAction.UpdateSubscriptions -> showUpdateSubDialog = true
            }
        },
        onSubscriptionMenu = { menuSubscription = it },
        onServerMenu = { guid, profile -> shareTarget = guid to profile },
        onAdd = { showAddSheet = true },
    )

    fun selectTab(target: MainTab) {
        if (tab == MainTab.Servers && target != tab) {
            // A filter left behind would silently narrow tests started from the home tab.
            if (searchQuery.isNotEmpty()) onAction(MainAction.Search(""))
            mainViewModel.selectServerChip(ServerChip.All)
        }
        tab = target
    }

    fun closeWelcome() {
        welcomeRequested = false
        welcomeDismissed = true
        mainViewModel.resetWelcome()
    }

    BackHandler(enabled = showWelcome || tab != MainTab.Home) {
        when {
            showWelcome -> closeWelcome()
            tab == MainTab.Servers && searchQuery.isNotEmpty() -> onAction(MainAction.Search(""))
            else -> selectTab(MainTab.Home)
        }
    }

    val homeAction: (MainAction) -> Unit = { action ->
        if (action is MainAction.TestGroup) testedGroupId = action.groupId
        if (action == MainAction.ToggleService && !isRunning && selectedGuid.isNullOrEmpty()) {
            // Without servers the first-launch screen adds them; otherwise one has to be picked.
            if (homeData?.totalServers == 0) welcomeRequested = true else selectTab(MainTab.Servers)
        } else {
            onAction(action)
        }
    }

    val isBulkTesting = uiState.isTesting &&
            (uiState.status == MainStatus.Testing || uiState.status is MainStatus.TestProgress)
    val busyUpdate = subscriptionRefresh?.takeIf { it.phase == RefreshPhase.LOADING }?.subscriptionId
    val busyTest = testedGroupId.takeIf { isBulkTesting }
    val homeState = HomeScreenState(
        data = homeData,
        isRunning = isRunning,
        isConnecting = uiState.isConnecting,
        selectedGuid = selectedGuid,
        speed = speed.takeIf { isRunning },
        // The check cell and the subscription card show a running test; only a finished one has text.
        testText = displayText.takeIf { uiState.status is MainStatus.ConnectionTest },
        busyGroupId = busyUpdate ?: busyTest,
        busyText = when {
            busyUpdate != null -> stringResource(R.string.anfim_updating)
            busyTest != null -> homeData?.subscriptions?.firstOrNull { it.id == busyTest }?.let { sub ->
                stringResource(
                    R.string.anfim_tested_count,
                    liveDelays.size.coerceAtMost(sub.serverCount),
                    sub.serverCount,
                )
            }
            else -> null
        },
        testingGroupId = busyTest,
        liveDelays = liveDelays,
        isSwitching = isSwitching,
        refresh = subscriptionRefresh,
        check = when (val status = uiState.status) {
            is MainStatus.ConnectionTest -> ConnectionCheck.Done(status.result.delayMillis)
            MainStatus.Testing -> ConnectionCheck.Running.takeIf { uiState.isTesting && busyTest == null }
            else -> null
        },
    )

    AnimatedContent(
        targetState = showWelcome,
        transitionSpec = {
            (fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 0.97f)) togetherWith fadeOut(tween(220))
        },
        modifier = Modifier.fillMaxSize(),
        label = "welcome",
    ) { welcome ->
        if (welcome) {
            WelcomeScreen(
                state = welcomeState,
                firstLaunch = (homeData?.totalServers ?: 0) == 0,
                onAction = onAction,
                onClose = { closeWelcome() },
                onCancel = {
                    welcomeRequested = true
                    mainViewModel.resetWelcome()
                },
                onEdited = { mainViewModel.resetWelcome() },
                onDone = {
                    selectTab(MainTab.Home)
                    closeWelcome()
                    mainViewModel.refreshHome()
                },
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (slideInHorizontally(tween(320)) { direction * it / 8 } + fadeIn(tween(320))) togetherWith
                                (slideOutHorizontally(tween(220)) { -direction * it / 8 } + fadeOut(tween(160)))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "tab",
                ) { current ->
                    tabStateHolder.SaveableStateProvider(current.name) {
                        when (current) {
                            MainTab.Home -> Box(Modifier.fillMaxSize()) {
                                HomeScreen(
                                    state = homeState,
                                    connectionStartedAt = mainViewModel::connectionStartedAt,
                                    connectedSeconds = mainViewModel::connectedSeconds,
                                    onAction = homeAction,
                                    onShowServers = { groupId ->
                                        if (groupId == null) onAction(MainAction.LocateSelectedServer)
                                        else onAction(MainAction.SelectGroup(groupId))
                                        selectTab(MainTab.Servers)
                                    },
                                    onAdd = { showAddSheet = true },
                                    onSubscriptionMenu = { menuSubscription = it },
                                    onServerMenu = { guid ->
                                        scope.launch {
                                            val profile = mainViewModel.serverProfile(guid) ?: return@launch
                                            shareTarget = guid to profile
                                        }
                                    },
                                    onOpenLink = { link -> Utils.openUri(context, link) },
                                    bottomPadding = PaddingValues(bottom = bottomSpace),
                                )
                                if (isLoading) {
                                    LinearProgressIndicator(
                                        Modifier
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.statusBars)
                                    )
                                }
                            }

                            MainTab.Servers -> Box(Modifier.fillMaxSize()) {
                                ServersScreen(
                                    state = ServersScreenState(
                                        groups = visibleGroups,
                                        selectedGroupId = uiState.selectedGroupId,
                                        data = homeData,
                                        isRunning = isRunning,
                                        selectedGuid = selectedGuid,
                                        searchQuery = searchQuery,
                                        chip = serverChip,
                                        favorites = favorites,
                                        sort = uiState.serverSort,
                                        doubleColumn = uiState.doubleColumnDisplay,
                                        locateTarget = uiState.locateTarget,
                                        testingGuids = testingGuids,
                                        liveDelays = liveDelays,
                                        refresh = subscriptionRefresh,
                                    ),
                                    groupState = mainViewModel::serverGroupState,
                                    callbacks = serversCallbacks,
                                    bottomPadding = PaddingValues(bottom = bottomSpace),
                                )
                                if (isLoading) {
                                    LinearProgressIndicator(
                                        Modifier
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.statusBars)
                                    )
                                }
                            }

                            MainTab.Settings -> SettingsTab(
                                onNavigate = onNavigate,
                                onAddSubscription = { welcomeRequested = true },
                                onUiSettingsChanged = { onAction(MainAction.UiSettingsChanged) },
                                bottomPadding = PaddingValues(bottom = bottomSpace),
                            )
                        }
                    }
                }
                FloatingNavBar(
                    selected = tab,
                    onSelect = { selectTab(it) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                if (showAddSheet) {
                    AddSheet(
                        onAction = onAction,
                        onAddByLink = { welcomeRequested = true },
                        onDismiss = { showAddSheet = false },
                    )
                }
            }
        }
    }
}
