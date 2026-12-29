package com.v2ray.ang.vm

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.enums.PingType
import com.v2ray.ang.extension.delay
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.matchesPattern
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.ui.mobile.home.HomeData
import com.v2ray.ang.ui.mobile.home.HomeLogic
import com.v2ray.ang.ui.mobile.home.HomeServer
import com.v2ray.ang.ui.mobile.home.HomeSubscription
import com.v2ray.ang.ui.mobile.home.ImportFailure
import com.v2ray.ang.ui.mobile.home.RefreshPhase
import com.v2ray.ang.ui.mobile.home.SubscriptionRefresh
import com.v2ray.ang.ui.mobile.home.TrafficSpeed
import com.v2ray.ang.ui.mobile.home.WelcomeState
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainServiceEvent
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.mobile.main.MainTestRequests
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.ui.mobile.main.component.ServerGroupUiState
import com.v2ray.ang.ui.mobile.main.component.ServerRowUiModel
import com.v2ray.ang.ui.mobile.main.component.buildServerRowUiModel
import com.v2ray.ang.ui.mobile.servers.ServerChip
import com.v2ray.ang.ui.mobile.servers.ServerSort
import com.v2ray.ang.ui.mobile.servers.ServersLogic
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.QRCodeDecoder
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.PatternSyntaxException

internal fun locateProfileGroupId(subscriptionId: String, groups: List<GroupMapItem>): String? {
    // A blank ID in an imported profile means Default; a blank UI group ID means All.
    val groupId = subscriptionId.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID }
    return groupId.takeIf { id -> groups.any { it.id == id } }
}

private fun applyTestDelayResults(
    servers: List<ServersCache>,
    updates: Map<String, Long>,
): List<ServersCache> = servers.map { server ->
    val delayMillis = updates[server.guid]
    if (delayMillis == null || delayMillis == server.testDelayMillis) {
        server
    } else {
        server.copy(testDelayMillis = delayMillis)
    }
}

private fun applyTestDelayResultsToRows(
    rows: List<ServerRowUiModel>,
    updates: Map<String, Long>,
): List<ServerRowUiModel> = rows.map { row ->
    val delayMillis = updates[row.guid]
    if (delayMillis == null || delayMillis == row.testDelayMillis) {
        row
    } else {
        row.copy(testDelayMillis = delayMillis)
    }
}

class MainViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : BaseViewModel(application) {

    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
    private val preloadDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    // Probe results are finite and must remain lossless until the ViewModel coalesces them.
    private val mainServiceEventChannel = Channel<MainServiceEvent>(Channel.UNLIMITED)

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val safeIntent = intent ?: return
            val requestId = safeIntent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID).orEmpty()
            val event = when (safeIntent.getIntExtra("key", 0)) {
                AppConfig.MSG_STATE_RUNNING -> MainServiceEvent.StateRunning
                AppConfig.MSG_STATE_NOT_RUNNING -> MainServiceEvent.StateNotRunning
                AppConfig.MSG_STATE_START_SUCCESS -> MainServiceEvent.StateStartSuccess
                AppConfig.MSG_STATE_START_FAILURE -> MainServiceEvent.StateStartFailure(
                    safeIntent.getStringExtra("content")
                )

                AppConfig.MSG_STATE_STOP_SUCCESS -> MainServiceEvent.StateStopSuccess
                AppConfig.MSG_MEASURE_DELAY_RESULT -> safeIntent
                    .serializable<ConnectionTestResult>("content")
                    ?.let { MainServiceEvent.MeasureDelayResult(it, requestId) }

                AppConfig.MSG_MEASURE_DELAY_CANCEL -> MainServiceEvent.MeasureDelayCancelled(requestId)

                AppConfig.MSG_MEASURE_CONFIG_SUCCESS -> safeIntent
                    .serializable<RealPingResult>("content")
                    ?.let { MainServiceEvent.MeasureConfigSuccess(it, requestId) }

                AppConfig.MSG_MEASURE_CONFIG_NOTIFY -> MainServiceEvent.MeasureConfigNotify(
                    safeIntent.getStringExtra("content").orEmpty(), requestId
                )

                AppConfig.MSG_MEASURE_CONFIG_FINISH -> MainServiceEvent.MeasureConfigFinish(
                    requestId
                )

                AppConfig.MSG_MEASURE_CONFIG_CANCEL -> MainServiceEvent.MeasureConfigCancelled(requestId)

                AppConfig.MSG_SPEED_RESULT -> safeIntent.getLongArrayExtra("content")
                    ?.takeIf { it.size == 2 }
                    ?.let { MainServiceEvent.Speed(upload = it[0], download = it[1]) }

                else -> null
            }
            event?.let { mainServiceEventChannel.trySend(it) }
        }
    }

    private fun registerServiceReceiver() {
        runCatching {
            ContextCompat.registerReceiver(
                app,
                serviceReceiver,
                IntentFilter(AppConfig.BROADCAST_ACTION_ACTIVITY),
                Utils.receiverFlags()
            )
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_REGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to register main service receiver", it)
        }
    }

    private fun unregisterServiceReceiver() {
        runCatching {
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_UNREGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister service client", it)
        }
        runCatching {
            app.unregisterReceiver(serviceReceiver)
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister main service receiver", it)
        }
        mainServiceEventChannel.close()
    }

    // ---------- UI state ----------
    private val _uiState = MutableStateFlow(
        MainUiState(
            selectedGroupId = getSelectedSubscriptionId(),
            selectedGuid = getSelectServer(),
            confirmRemove = getConfirmRemove(),
            doubleColumnDisplay = getDoubleColumnDisplay(),
            serverSort = getServerSort(),
            searchQuery = savedStateHandle[SEARCH_QUERY_KEY] ?: ""
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    // ---------- Home screen ----------
    private val _homeData = MutableStateFlow<HomeData?>(null)
    internal val homeData: StateFlow<HomeData?> = _homeData.asStateFlow()
    private var homeJob: Job? = null

    private val _welcomeState = MutableStateFlow<WelcomeState>(WelcomeState.Idle)
    internal val welcomeState: StateFlow<WelcomeState> = _welcomeState.asStateFlow()
    private var welcomeJob: Job? = null
    private val welcomeMutex = Mutex()
    private var connectTimeoutJob: Job? = null

    /** Null until the service reports a speed, which it only does with the speed setting on. */
    private val _speed = MutableStateFlow<TrafficSpeed?>(null)
    internal val speed: StateFlow<TrafficSpeed?> = _speed.asStateFlow()

    /** Delays of the latest group test, so rows fill in while it is still running. */
    private val _liveDelays = MutableStateFlow<Map<String, Long>>(emptyMap())
    internal val liveDelays: StateFlow<Map<String, Long>> = _liveDelays.asStateFlow()

    /** True while a connected tunnel is being restarted on a newly picked server. */
    private val _isSwitching = MutableStateFlow(false)
    internal val isSwitching: StateFlow<Boolean> = _isSwitching.asStateFlow()
    private var switchTimeoutJob: Job? = null

    /** The subscription update started from the home card, until its animation has played. */
    private val _subscriptionRefresh = MutableStateFlow<SubscriptionRefresh?>(null)
    internal val subscriptionRefresh: StateFlow<SubscriptionRefresh?> = _subscriptionRefresh.asStateFlow()
    private var subscriptionRefreshJob: Job? = null

    // ---------- Servers screen ----------
    private val _serverChip = MutableStateFlow<ServerChip>(ServerChip.All)
    internal val serverChip: StateFlow<ServerChip> = _serverChip.asStateFlow()

    private val _favorites = MutableStateFlow(MmkvManager.decodeFavoriteServers())
    internal val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()
    private var favoritesJob: Job? = null

    /** Servers of the running group test; those without a result yet show as being measured. */
    private val _testingGuids = MutableStateFlow<Set<String>>(emptySet())
    internal val testingGuids: StateFlow<Set<String>> = _testingGuids.asStateFlow()

    /** Reading a custom configuration to name its protocols is worth doing only once. */
    private val protocolCache = ConcurrentHashMap<String, List<HomeLogic.Outbound>>()

    // ---------- Keyword filtering ----------
    private var filterJob: Job? = null

    // ---------- Groups & cache ----------
    private val cacheMutex = Mutex()
    private val groupDataCache = mutableMapOf<String, List<ServersCache>>()
    private val groupUiFlows = ConcurrentHashMap<String, MutableStateFlow<ServerGroupUiState>>()
    private val groupServerFlows = ConcurrentHashMap<String, StateFlow<List<ServersCache>>>()
    private val groupLoadMutexes = ConcurrentHashMap<String, Mutex>()
    private val serverOrderPersistenceJobs = mutableMapOf<String, Job>()

    private var setupGroupJob: Job? = null
    private var preloadJob: Job? = null
    private var selectedGroupLoadJob: Job? = null
    private var reloadJob: Job? = null
    private var testResultFlushJob: Job? = null
    private val pendingTestResults = linkedMapOf<String, Long>()

    private val testRequests = MainTestRequests()
    private var bulkTestJob: Job? = null

    private val initialPageReady = CompletableDeferred<Unit>()

    internal suspend fun awaitInitialProfilePage() = initialPageReady.await()

    // ---------- Service events ----------
    init {
        registerServiceReceiver()
        collectServiceEvents()
        setupGroupTab()
    }

    private fun collectServiceEvents() {
        viewModelScope.launch {
            mainServiceEventChannel.receiveAsFlow().collect { event ->
                handleServiceEvent(event)
            }
        }
    }

    private fun handleServiceEvent(event: MainServiceEvent) {
        when (event) {
            MainServiceEvent.StateRunning -> updateRunningState(true, clearTestingText = false)
            MainServiceEvent.StateNotRunning -> updateRunningState(false, clearTestingText = false)
            MainServiceEvent.StateStartSuccess -> {
                endServerSwitch()
                toastSuccess(R.string.toast_services_success)
                updateRunningState(true)
            }

            is MainServiceEvent.StateStartFailure -> {
                endServerSwitch()
                if (!event.message.isNullOrBlank()) {
                    toastError(event.message)
                } else {
                    toastError(R.string.toast_services_failure)
                }
                updateRunningState(false)
            }

            MainServiceEvent.StateStopSuccess -> updateRunningState(false)
            is MainServiceEvent.Speed -> {
                if (uiState.value.isRunning) _speed.value = TrafficSpeed(event.upload, event.download)
            }

            is MainServiceEvent.MeasureDelayResult -> {
                if (!uiState.value.isRunning) return
                _uiState.update { it.copy(isTesting = false, status = MainStatus.ConnectionTest(event.result)) }
            }

            is MainServiceEvent.MeasureConfigSuccess -> {
                val request = testRequests.bulk?.takeIf { it.id == event.requestId } ?: return
                queueTestResult(event.result, request)
            }

            is MainServiceEvent.MeasureConfigNotify -> {
                if (event.requestId == testRequests.bulk?.id) {
                    _uiState.update { it.copy(status = MainStatus.TestProgress(event.progress)) }
                }
            }

            is MainServiceEvent.MeasureConfigFinish -> {
                val request = testRequests.bulk?.takeIf { it.id == event.requestId } ?: return
                val scheduledFlush = testResultFlushJob
                testResultFlushJob = viewModelScope.launch {
                    scheduledFlush?.cancelAndJoin()
                    if (testRequests.bulk?.id != request.id) return@launch
                    flushPendingTestResults(request)
                    onTestsFinished(request.id)
                }
            }

            is MainServiceEvent.MeasureDelayCancelled -> {
                //if (testRequests.completeCurrent(event.requestId)) resetTestStatus()
            }

            is MainServiceEvent.MeasureConfigCancelled -> {
                if (testRequests.completeBulk(event.requestId) != null) {
                    cancelPendingTestResults()
                    resetTestStatus()
                }
            }
        }
    }

    private fun queueTestResult(result: RealPingResult, request: MainTestRequests.Bulk) {
        pendingTestResults[result.guid] = result.delayMillis
        if (testResultFlushJob?.isActive == true) return

        testResultFlushJob = viewModelScope.launch {
            while (pendingTestResults.isNotEmpty()) {
                delay(TEST_RESULT_FLUSH_INTERVAL_MS)
                flushPendingTestResults(request)
            }
        }
    }

    private suspend fun flushPendingTestResults(request: MainTestRequests.Bulk) {
        if (pendingTestResults.isEmpty()) return
        if (testRequests.bulk?.id != request.id) return

        val updates = cacheMutex.withLock {
            val drained = pendingTestResults.toMap()
            pendingTestResults.clear()
            groupDataCache[request.groupId]?.let { cached ->
                groupDataCache[request.groupId] = applyTestDelayResults(cached, drained)
            }
            drained
        }
        if (updates.isEmpty()) return
        if (testRequests.bulk?.id != request.id) return
        _liveDelays.update { it + updates }
        mutableServerGroupState(request.groupId).update { current ->
            current.copy(
                servers = applyTestDelayResults(current.servers, updates),
                rows = applyTestDelayResultsToRows(current.rows, updates),
            )
        }
    }

    internal fun formatStatus(status: MainStatus): String = when (status) {
        MainStatus.Disconnected -> getString(R.string.connection_not_connected)
        MainStatus.Connected -> getString(R.string.connection_connected)
        MainStatus.Testing -> getString(R.string.connection_test_testing)
        is MainStatus.TestProgress -> getString(
            R.string.connection_running_task_left,
            status.progress
        )

        is MainStatus.ConnectionTest -> formatConnectionTestResult(status.result)
    }

    private fun formatConnectionTestResult(result: ConnectionTestResult): String {
        val status = if (result.delayMillis >= 0) {
            val delay = getString(R.string.server_test_delay_value, result.delayMillis)
            getString(R.string.connection_test_available, delay)
        } else {
            val detail = result.errorMessage.ifBlank {
                getString(R.string.connection_test_empty_message)
            }
            getString(R.string.connection_test_error, detail)
        }

        if (result.delayMillis < 0 || (result.country == null && result.ipAddress == null)) {
            return status
        }

        val unknown = getString(R.string.value_unknown)
        return "$status\n(${result.country ?: unknown}) ${result.ipAddress ?: unknown}"
    }

    // ---------- Public state accessors ----------
    fun serversForGroup(groupId: String): StateFlow<List<ServersCache>> =
        groupServerFlows.computeIfAbsent(groupId) {
            val groupState = mutableServerGroupState(groupId)
            groupState
                .map { it.servers }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
                    initialValue = groupState.value.servers,
                )
        }

    internal fun serverGroupState(groupId: String): StateFlow<ServerGroupUiState> =
        mutableServerGroupState(groupId).asStateFlow()

    private fun mutableServerGroupState(groupId: String): MutableStateFlow<ServerGroupUiState> =
        groupUiFlows.computeIfAbsent(groupId) { MutableStateFlow(ServerGroupUiState()) }

    private fun currentServers(): List<ServersCache> =
        mutableServerGroupState(uiState.value.selectedGroupId).value.servers

    // ---------- Action handler ----------
    fun onAction(action: MainAction) {
        when (action) {
            MainAction.Initialize -> initialize()
            MainAction.RefreshGroups -> setupGroupTab(forceRefresh = true)
            MainAction.TestAllServers -> testAllRealPing(PingType.TCP)
            MainAction.TestRealAllServers -> testAllRealPing(PingType.REAL)
            MainAction.CancelTesting -> cancelAllPing()
            MainAction.RemoveAllServers -> removeAllServerAsync()
            MainAction.RemoveDuplicateServers -> removeDuplicateServerAsync()
            MainAction.RemoveInvalidServers -> removeInvalidServerAsync()
            MainAction.SortByTestResults -> sortByTestResultsAsync()
            MainAction.UpdateSubscriptions -> updateSubscriptions()
            is MainAction.UpdateGroupSubscription -> refreshSubscription(action.groupId)
            MainAction.ExportAll -> exportAllAsync()
            is MainAction.SelectGroup -> subscriptionIdChanged(action.groupId)
            is MainAction.SelectServer -> updateSelectedGuid(action.guid)
            is MainAction.RemoveServer -> removeServerAndRefresh(action.guid)
            is MainAction.Search -> filterConfig(action.query)
            is MainAction.ImportBatchConfig -> importBatchConfig(action.configText)
            MainAction.ImportClipboard -> importClipboardAsync()
            is MainAction.WelcomeImport -> importFromWelcome(action.text)
            is MainAction.TestGroup -> testGroup(action.groupId)
            is MainAction.ShareClipboard -> {
                AngConfigManager.share2Clipboard(app, action.guid)
            }

            is MainAction.ShareFullContent -> shareFullContentAsync(action.guid)
            is MainAction.LocateHandled -> consumeLocateTarget(action.target)
            is MainAction.MoveServer -> moveServer(action)
            is MainAction.ShareQRCode -> {
                val bitmap = share2QRCode(action.guid)
                _uiState.update { it.copy(shareQRCodeBitmap = bitmap) }
            }

            MainAction.DismissQRCodeDialog -> {
                _uiState.update { it.copy(shareQRCodeBitmap = null) }
            }

            MainAction.Exit,
            MainAction.ToggleService,
            MainAction.TestCurrentServer,
            MainAction.ImportQRcode,
            MainAction.ImportConfigLocal,
            MainAction.WelcomeScanQRcode,
            MainAction.WelcomePickFile,
            is MainAction.EditSubscription,
            is MainAction.ImportManually,
            MainAction.RestartService,
            MainAction.UiSettingsChanged,
            MainAction.LocateSelectedServer,
            is MainAction.EditServer -> {
                // Handled by Activity via its onAction lambda
            }
        }
    }

    // ---------- Initialization ----------
    fun initialize() {
        viewModelScope.launch(preloadDispatcher) {
            try {
                initialPageReady.await()
                delay(32)
                initAssets()
                syncSubscriptions()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Main background initialization failed", error)
            }
        }
    }

    fun refreshUiSettings() {
        _uiState.update {
            it.copy(
                confirmRemove = getConfirmRemove(),
                doubleColumnDisplay = getDoubleColumnDisplay(),
                serverSort = getServerSort(),
            )
        }
    }

    // ---------- Group & server loading ----------
    private suspend fun buildServersCache(guids: List<String>): List<ServersCache> =
        guids.mapNotNull { guid ->
            currentCoroutineContext().ensureActive()
            val profile = decodeServerConfig(guid) ?: return@mapNotNull null
            val affiliation = decodeAffiliationInfo(guid)
            ServersCache(
                guid = guid,
                profile = profile.copy(),
                testDelayMillis = affiliation?.testDelayMillis ?: 0L
            )
        }

    private suspend fun loadGroup(
        groupId: String,
        forceRefresh: Boolean = false
    ): List<ServersCache> {
        val loadMutex = groupLoadMutexes.computeIfAbsent(groupId) { Mutex() }
        return loadMutex.withLock {
            if (!forceRefresh) {
                cacheMutex.withLock { groupDataCache[groupId]?.let { return@withLock it } }
            }
            val servers = buildServersCache(getServerGuidList(groupId))
            currentCoroutineContext().ensureActive()
            cacheMutex.withLock { groupDataCache[groupId] = servers }
            servers
        }
    }

    private fun applyKeywordFilter(servers: List<ServersCache>, keyword: String): List<ServersCache> {
        if (keyword.isEmpty()) return servers
        val regex = try {
            Regex(keyword, RegexOption.IGNORE_CASE)
        } catch (_: PatternSyntaxException) {
            return servers
        }
        return servers.filter { cache ->
            val profile = cache.profile
            profile.remarks.matchesPattern(regex, keyword) ||
                    profile.description.orEmpty().matchesPattern(regex, keyword) ||
                    profile.server.orEmpty().matchesPattern(regex, keyword) ||
                    profile.configType.name.matchesPattern(regex, keyword) ||
                    HomeLogic.describeOutbounds(outboundsOf(cache.guid, profile)).orEmpty()
                        .matchesPattern(regex, keyword)
        }
    }

    private fun updateGroupUi(groupId: String, servers: List<ServersCache>) {
        val keyword = uiState.value.searchQuery.trim()
        val chip = _serverChip.value
        var filteredServers = applyKeywordFilter(servers, keyword)
        var rows = buildServerRows(groupId, filteredServers)
        if (chip != ServerChip.All) {
            val favorites = _favorites.value
            rows = rows.filter { row -> ServersLogic.matches(chip, row.favoriteKey() in favorites, row.protocols) }
            val visible = rows.mapTo(HashSet()) { it.guid }
            filteredServers = filteredServers.filter { it.guid in visible }
        }
        mutableServerGroupState(groupId).value = ServerGroupUiState(
            servers = filteredServers,
            rows = rows,
            isFiltered = keyword.isNotEmpty() || chip != ServerChip.All,
            protocols = servers.flatMap { HomeLogic.protocolNames(outboundsOf(it.guid, it.profile)) }.distinct(),
        )
    }

    private fun ServerRowUiModel.favoriteKey(): String =
        ServersLogic.favoriteKey(profile.subscriptionId, profile.remarks)

    private fun outboundsOf(guid: String, profile: ProfileItem): List<HomeLogic.Outbound> =
        protocolCache.getOrPut(guid) {
            if (profile.configType == EConfigType.CUSTOM) {
                MmkvManager.decodeServerRaw(guid)?.let(HomeLogic::outboundsOfConfig).orEmpty()
            } else {
                listOf(HomeLogic.Outbound(profile.configType.name, profile.network, profile.security))
            }
        }

    /** The server list is "everything" only without a group, a search or a chip narrowing it. */
    private fun isShowingEverything(): Boolean =
        uiState.value.selectedGroupId.isEmpty() &&
                uiState.value.searchQuery.isEmpty() &&
                _serverChip.value == ServerChip.All

    internal fun selectServerChip(chip: ServerChip) {
        if (chip == _serverChip.value) return
        _serverChip.value = chip
        refilterGroups()
    }

    internal fun toggleFavorite(profile: ProfileItem) {
        val key = ServersLogic.favoriteKey(profile.subscriptionId, profile.remarks)
        val updated = _favorites.value.let { if (key in it) it - key else it + key }
        _favorites.value = updated
        val previous = favoritesJob
        favoritesJob = viewModelScope.launch {
            previous?.join()
            withContext(ioDispatcher) { MmkvManager.encodeFavoriteServers(updated) }
            refreshHome()
        }
        if (_serverChip.value == ServerChip.Favorites) refilterGroups()
    }

    private fun refilterGroups() {
        filterJob?.cancel()
        filterJob = viewModelScope.launch(defaultDispatcher) {
            val snapshot = cacheMutex.withLock { groupDataCache.toMap() }
            ensureActive()
            snapshot.forEach { (groupId, servers) ->
                ensureActive()
                updateGroupUi(groupId, servers)
            }
        }
    }

    private fun buildServerRows(groupId: String, servers: List<ServersCache>): List<ServerRowUiModel> {
        val subscriptionRemarks = if (groupId.isEmpty()) {
            servers.asSequence()
                .map { it.profile.subscriptionId }
                .filter { it.isNotEmpty() }
                .distinct()
                .associateWith { subscriptionId ->
                    decodeSubscription(subscriptionId)?.remarks.orEmpty()
                }
        } else {
            emptyMap()
        }
        return servers.map { server ->
            val row = buildServerRowUiModel(
                server = server,
                subscriptionRemarks = subscriptionRemarks[server.profile.subscriptionId].orEmpty()
            )
            val outbounds = outboundsOf(server.guid, server.profile)
            row.copy(
                protocolLabel = HomeLogic.describeOutbounds(outbounds) ?: row.typeDescription,
                protocols = HomeLogic.protocolNames(outbounds),
            )
        }
    }

    private fun resolveSelectedGroup(groups: List<GroupMapItem>): String {
        val current = uiState.value.selectedGroupId
        val resolved = when {
            groups.isEmpty() -> ""
            groups.any { it.id == current } -> current
            else -> groups.first().id
        }
        if (resolved != current) {
            setSelectedSubscriptionId(resolved)
        }
        return resolved
    }

    private fun radialPreloadOrder(groups: List<GroupMapItem>, selectedIndex: Int): List<String> {
        if (groups.isEmpty()) return emptyList()
        val result = ArrayList<String>((groups.size - 1).coerceAtLeast(0))
        for (distance in 1 until groups.size) {
            val right = selectedIndex + distance
            val left = selectedIndex - distance
            if (right in groups.indices) result += groups[right].id
            if (left in groups.indices) result += groups[left].id
        }
        return result
    }

    fun setupGroupTab(forceRefresh: Boolean = false): Job {
        setupGroupJob?.cancel()
        preloadJob?.cancel()
        selectedGroupLoadJob?.cancel()

        return viewModelScope.launch(ioDispatcher) {
            try {
                if (forceRefresh) {
                    cacheMutex.withLock { groupDataCache.clear() }
                    protocolCache.clear()
                }
                val groups = getSubscriptions().map {
                    GroupMapItem(
                        id = it.guid,
                        remarks = HomeLogic.displayName(it.subscription.remarks, it.subscription.usageInfo?.title),
                    )
                }
                val selectedGroup = resolveSelectedGroup(groups)
                val validIds = groups.mapTo(HashSet()) { it.id }
                groupUiFlows.keys.removeAll { it !in validIds }
                groupServerFlows.keys.removeAll { it !in validIds }
                groupLoadMutexes.keys.removeAll { it !in validIds }

                _uiState.update {
                    it.copy(
                        groups = groups,
                        selectedGroupId = selectedGroup,
                        selectedGuid = getSelectServer(),
                        dataRevision = it.dataRevision + 1,
                    )
                }
                groups.forEach { mutableServerGroupState(it.id) }

                if (groups.isEmpty()) {
                    cacheMutex.withLock { groupDataCache.clear() }
                    return@launch
                }

                val selectedServers = loadGroup(selectedGroup, forceRefresh)
                updateGroupUi(selectedGroup, selectedServers)

                if (!initialPageReady.isCompleted) {
                    initialPageReady.complete(Unit)
                }

                val selectedIndex =
                    groups.indexOfFirst { it.id == selectedGroup }.coerceAtLeast(0)
                val preloadOrder = radialPreloadOrder(groups, selectedIndex)
                preloadJob = viewModelScope.launch(preloadDispatcher) {
                    preloadOrder.forEach { groupId ->
                        ensureActive()
                        delay(32)
                        val servers = loadGroup(groupId, forceRefresh)
                        updateGroupUi(groupId, servers)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to set up group tabs", error)
            } finally {
                if (!initialPageReady.isCompleted) {
                    initialPageReady.complete(Unit)
                }
            }
        }.also { setupGroupJob = it }
    }

    // ---------- Business actions (coroutine-based) ----------
    private fun importClipboardAsync() {
        try {
            val text = Utils.getClipboard(app)
            importBatchConfig(text)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to import config from clipboard", e)
            toastError(R.string.toast_failure)
        }
    }

    private fun shareFullContentAsync(guid: String) {
        launchLoading {
            val result = withContext(ioDispatcher) {
                AngConfigManager.shareFullContent2Clipboard(app, guid)
            }
            if (result == 0) toastSuccess(R.string.toast_success)
            else toastError(R.string.toast_failure)
        }
    }

    private fun importBatchConfig(configText: String) {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val (count, countSub) = importBatchConfigFromText(
                        configText, uiState.value.selectedGroupId, true
                    )
                    when {
                        count > 0 -> {
                            toast(getString(R.string.title_import_config_count, count))
                            setupGroupTab(forceRefresh = true)
                        }

                        countSub > 0 -> setupGroupTab(forceRefresh = true)
                        else -> toastError(R.string.toast_failure)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Failed to import batch config", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }



    private fun updateSubscriptions(subId: String = uiState.value.selectedGroupId) {
        SubscriptionUpdateViewModel(app).updateSubscriptions(
            subId = subId,
            onLoadingStateChanged = { loading -> setLoading(loading) },
            onUpdated = { setupGroupTab(forceRefresh = true) }
        )
    }

    private fun exportAllAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val groupId = uiState.value.selectedGroupId
                    val list = if (isShowingEverything()) {
                        getServerGuidList(groupId)
                    } else {
                        currentServers().map { it.guid }
                    }
                    val ret = shareNonCustomConfigsToClipboard(list)
                    if (ret > 0) {
                        toast(getString(R.string.title_export_config_count, ret))
                    } else {
                        toastError(R.string.toast_failure)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Export failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeAllServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val count =
                        if (isShowingEverything()) {
                            removeAllServer()
                        } else {
                            val guids = currentServers().map { it.guid }
                            guids.forEach { removeServer(it) }
                            guids.size
                        }
                    viewModelScope.launch(ioDispatcher) {
                        cacheMutex.withLock { groupDataCache.clear() }
                    }
                    setupGroupTab(forceRefresh = true)
                    toast(getString(R.string.title_del_config_count, count))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete all failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeDuplicateServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val seen = HashSet<ProfileItem>()
                    val duplicates = ArrayList<String>()
                    currentServers().forEach { server ->
                        val profile = server.profile
                        if (!profile.configType.isComplexType()) {
                            val identity = profile.duplicateIdentity()
                            if (!seen.add(identity)) duplicates += server.guid
                        }
                    }
                    duplicates.forEach { removeServer(it) }
                    setupGroupTab(forceRefresh = true)
                    toast(getString(R.string.title_del_duplicate_config_count, duplicates.size))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete duplicate failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeInvalidServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val count = removeInvalidServerInternal()
                    viewModelScope.launch(ioDispatcher) {
                        cacheMutex.withLock { groupDataCache.clear() }
                        setupGroupTab(forceRefresh = true)
                    }
                    toast(getString(R.string.title_del_config_count, count))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete invalid failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeInvalidServerInternal(): Int {
        val visibleServersOnly = !isShowingEverything()
        return if (visibleServersOnly) {
            currentServers().sumOf { server ->
                removeInvalidServer(server.guid)
            }
        } else {
            removeInvalidServersInGroup("")
        }
    }

    private fun sortByTestResultsAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    sortByTestResultsInternal()
                    cacheMutex.withLock { groupDataCache.clear() }
                    setupGroupTab(forceRefresh = true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Sort by test results failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun sortByTestResultsInternal() {
        val subs = if (uiState.value.selectedGroupId.isEmpty()) {
            getSubsList()
        } else {
            listOf(uiState.value.selectedGroupId)
        }
        subs.forEach { sortByTestResultsForSub(it) }
    }

    fun subscriptionIdChanged(id: String) {
        if (_uiState.value.groups.none { it.id == id }) return
        mutableServerGroupState(id)
        if (uiState.value.selectedGroupId != id) {
            setSelectedSubscriptionId(id)
            _uiState.update { it.copy(selectedGroupId = id) }
        }
        selectedGroupLoadJob?.cancel()
        selectedGroupLoadJob = viewModelScope.launch(ioDispatcher) {
            try {
                updateGroupUi(id, loadGroup(id))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to load selected group: $id", error)
            }
        }
    }

    fun reloadAllGroups(groupIds: List<String>) {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch(preloadDispatcher) {
            // An edited server may carry another protocol now.
            protocolCache.clear()
            val selected = uiState.value.selectedGroupId
            val order = buildList {
                if (selected in groupIds) add(selected)
                addAll(groupIds.filter { it != selected })
            }
            order.forEachIndexed { index, groupId ->
                ensureActive()
                if (index > 0) delay(32)
                updateGroupUi(groupId, loadGroup(groupId, forceRefresh = true))
            }
            _uiState.update { it.copy(dataRevision = it.dataRevision + 1) }
        }
    }

    fun filterConfig(keyword: String) {
        if (keyword == uiState.value.searchQuery) return
        savedStateHandle[SEARCH_QUERY_KEY] = keyword
        _uiState.update { it.copy(searchQuery = keyword) }
        filterJob?.cancel()
        filterJob = viewModelScope.launch(defaultDispatcher) {
            delay(300)
            val snapshot = cacheMutex.withLock { groupDataCache.toMap() }
            ensureActive()
            snapshot.forEach { (groupId, servers) ->
                ensureActive()
                updateGroupUi(groupId, servers)
            }
        }
    }

    fun updateSelectedGuid(guid: String) {
        setSelectServer(guid)
        _uiState.update { it.copy(selectedGuid = guid) }
    }

    fun refreshSelectedGuid() {
        _uiState.update { it.copy(selectedGuid = getSelectServer()) }
    }

    fun removeServerAndRefresh(guid: String) {
        if (guid == uiState.value.selectedGuid) {
            toast(R.string.toast_action_not_allowed)
            return
        }
        viewModelScope.launch(ioDispatcher) {
            removeServer(guid)
            cacheMutex.withLock { groupDataCache.clear() }
            setupGroupTab(forceRefresh = true).join()
        }
    }

    private fun moveServer(action: MainAction.MoveServer) {
        val groupId = action.groupId
        val groupFlow = groupUiFlows[groupId] ?: return
        val current = groupFlow.value
        if (!current.canReorder(groupId, uiState.value.searchQuery)) return
        groupFlow.value = current.moveServer(action.fromGuid, action.toGuid) ?: return
        // Keep immediate D-pad feedback, but apply queued moves by GUID to the stored index.
        val previousPersistenceJob = serverOrderPersistenceJobs[groupId]
        serverOrderPersistenceJobs[groupId] = viewModelScope.launch {
            previousPersistenceJob?.join()
            val saved = withContext(ioDispatcher) {
                try {
                    val order = moveServerInGroup(groupId, action.fromGuid, action.toGuid)
                    cacheMutex.withLock {
                        val cached = groupDataCache.remove(groupId)?.associateBy { it.guid }
                        if (order != null && cached != null && order.size == cached.size && order.all(cached::containsKey)) {
                            groupDataCache[groupId] = order.map(cached::getValue)
                        }
                    }
                    order != null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    LogUtil.e(AppConfig.TAG, "Failed to save profile order for group: $groupId", error)
                    false
                }
            }
            if (serverOrderPersistenceJobs[groupId] == coroutineContext[Job]) {
                serverOrderPersistenceJobs.remove(groupId)
                if (!saved) setupGroupTab(forceRefresh = true)
            }
        }
    }

    // ---------- Testing ----------
    fun cancelAllPing() {
        bulkTestJob?.cancel()
        bulkTestJob = null
        testRequests.cancelBulk()
        testRequests.invalidateCurrent()
        cancelPendingTestResults()
        resetTestStatus()
        cancelAllPingService()
    }

    private fun resetTestStatus() {
        if (testRequests.bulk == null) _testingGuids.value = emptySet()
        _uiState.update {
            it.copy(
                isTesting = testRequests.isTesting,
                status = if (testRequests.isTesting) MainStatus.Testing
                else if (it.isRunning) MainStatus.Connected else MainStatus.Disconnected
            )
        }
    }

    fun testAllRealPing(pingType: PingType = SettingsManager.getPingType()) {
        val narrowed = uiState.value.searchQuery.isNotEmpty() || _serverChip.value != ServerChip.All
        runGroupTest(currentServers().map { it.guid }, narrowed, pingType)
    }

    /**
     * Tests the servers of one card. On the combined tab the card is a part of the list that is
     * shown, so its servers are named one by one and the tab stays where it is.
     */
    internal fun testSection(sectionId: String) {
        val groupId = uiState.value.selectedGroupId
        if (groupId == sectionId) {
            testAllRealPing()
            return
        }
        if (groupId.isNotEmpty()) return
        val guids = currentServers()
            .filter { it.profile.subscriptionId.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID } == sectionId }
            .map { it.guid }
        runGroupTest(guids, explicit = true, pingType = SettingsManager.getPingType())
    }

    /** @param explicit send the servers themselves instead of letting the service take the group. */
    private fun runGroupTest(serverGuids: List<String>, explicit: Boolean, pingType: PingType) {
        cancelAllPing()
        val groupId = uiState.value.selectedGroupId
        if (serverGuids.isEmpty()) return
        val resetGuids = serverGuids.toHashSet()
        mutableServerGroupState(groupId).update { current ->
            current.copy(
                servers = current.servers.map { server ->
                    if (server.guid !in resetGuids || server.testDelayMillis == 0L) server
                    else server.copy(testDelayMillis = 0L)
                },
                rows = current.rows.map { row ->
                    if (row.guid !in resetGuids || row.testDelayMillis == 0L) row
                    else row.copy(testDelayMillis = 0L)
                }
            )
        }
        val request = testRequests.beginBulk(groupId)
        _liveDelays.value = emptyMap()
        _testingGuids.value = resetGuids
        val message = TestServiceMessage(
            key = AppConfig.MSG_MEASURE_CONFIG_START,
            // A part of the combined list must not trigger work on a whole subscription.
            subscriptionId = groupId,
            serverGuids = if (explicit) serverGuids else emptyList(),
            pingType = pingType
        )
        _uiState.update {
            it.copy(
                isTesting = true,
                status = MainStatus.Testing
            )
        }
        bulkTestJob = viewModelScope.launch {
            withContext(ioDispatcher) {
                clearAllTestDelayResults(serverGuids)
                cacheMutex.withLock {
                    groupDataCache[groupId]?.let { cached ->
                        groupDataCache[groupId] = cached.map { server ->
                            if (server.guid !in resetGuids || server.testDelayMillis == 0L) server
                            else server.copy(testDelayMillis = 0L)
                        }
                    }
                }
            }
            sendMsg2TestService(message, request.id)
        }
    }

    private fun cancelPendingTestResults() {
        testResultFlushJob?.cancel()
        testResultFlushJob = null
        pendingTestResults.clear()
    }

    fun testCurrentServerRealPing() {
        if (!uiState.value.isRunning) return
        _uiState.update { it.copy(isTesting = true, status = MainStatus.Testing) }
        testCurrentServerRealPingService("")
    }

    private fun onTestsFinished(requestId: String) {
        if (testRequests.completeBulk(requestId) == null) return
        resetTestStatus()
        val autoPicked = autoPickedGuid
        autoPickedGuid = null
        viewModelScope.launch(ioDispatcher) {
            if (autoPicked != null) pickFastestServer(autoPicked)
            cacheMutex.withLock { groupDataCache.clear() }
            reloadAllGroups(_uiState.value.groups.map { it.id })
        }
    }

    fun triggerLocateSelectedServer() {
        // A search or a chip could hide the very server that is being looked for.
        filterConfig("")
        selectServerChip(ServerChip.All)
        viewModelScope.launch(ioDispatcher) {
            val selected = getSelectServer() ?: return@launch
            val profile = decodeServerConfig(selected) ?: return@launch
            val groupId = locateProfileGroupId(profile.subscriptionId, uiState.value.groups) ?: return@launch
            updateGroupUi(groupId, loadGroup(groupId))
            if (_uiState.value.selectedGroupId != groupId) {
                setSelectedSubscriptionId(groupId)
            }
            val target = LocateTarget(groupId, selected)
            _uiState.update {
                it.copy(selectedGroupId = groupId, locateTarget = target)
            }
        }
    }

    private fun consumeLocateTarget(target: LocateTarget) {
        _uiState.update { state ->
            if (state.locateTarget == target) state.copy(locateTarget = null) else state
        }
    }

    // ---------- Home subscription card ----------
    private fun refreshSubscription(subscriptionId: String) {
        if (_subscriptionRefresh.value?.phase == RefreshPhase.LOADING) return
        subscriptionRefreshJob?.cancel()
        subscriptionRefreshJob = viewModelScope.launch {
            val before = lastUpdated(subscriptionId)
            val started = SystemClock.elapsedRealtime()
            _subscriptionRefresh.value = SubscriptionRefresh(subscriptionId, RefreshPhase.LOADING)
            val finished = CompletableDeferred<Unit>()
            SubscriptionUpdateViewModel(app).updateSubscriptions(
                subId = subscriptionId,
                onLoadingStateChanged = { loading ->
                    setLoading(loading)
                    if (!loading) finished.complete(Unit)
                },
                onUpdated = { setupGroupTab(forceRefresh = true) },
            )
            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)) {
                // The update runs in a service then, which only shows in the stored time.
                withTimeoutOrNull(SERVICE_UPDATE_TIMEOUT_MS) {
                    while (lastUpdated(subscriptionId) <= before) delay(500)
                }
            } else {
                finished.await()
            }
            // A cached answer arrives at once; the animation still has to be seen.
            delay((MIN_REFRESH_MS - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0L))
            if (lastUpdated(subscriptionId) > before) {
                setupGroupTab(forceRefresh = true).join()
                refreshHome()
                homeJob?.join()
                _subscriptionRefresh.value = SubscriptionRefresh(subscriptionId, RefreshPhase.DONE)
                delay(REFRESH_DONE_MS)
            }
            _subscriptionRefresh.value = null
        }
    }

    private suspend fun lastUpdated(subscriptionId: String): Long = withContext(ioDispatcher) {
        MmkvManager.decodeSubscription(subscriptionId)?.lastUpdated ?: 0L
    }

    internal fun copySubscriptionLink(subscriptionId: String) {
        viewModelScope.launch {
            val url = subscriptionUrl(subscriptionId) ?: return@launch
            Utils.setClipboard(app, url)
            toastSuccess(R.string.toast_success)
        }
    }

    internal fun showSubscriptionQRCode(subscriptionId: String) {
        viewModelScope.launch {
            val url = subscriptionUrl(subscriptionId) ?: return@launch
            val bitmap = withContext(defaultDispatcher) { QRCodeDecoder.createQRCode(url) }
            if (bitmap == null) toastError(R.string.toast_failure)
            else _uiState.update { it.copy(shareQRCodeBitmap = bitmap) }
        }
    }

    private suspend fun subscriptionUrl(subscriptionId: String): String? = withContext(ioDispatcher) {
        MmkvManager.decodeSubscription(subscriptionId)?.url?.takeIf { it.isNotBlank() }
    }

    /** Removes the subscription together with its servers. */
    internal fun deleteSubscription(subscriptionId: String) {
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { SettingsManager.removeSubscriptionWithDefault(subscriptionId) }
                setupGroupTab(forceRefresh = true).join()
                refreshHome()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to delete subscription $subscriptionId", error)
                toastError(R.string.toast_failure)
            }
        }
    }

    // ---------- Home screen data ----------
    internal fun refreshHome() {
        homeJob?.cancel()
        homeJob = viewModelScope.launch(ioDispatcher) {
            try {
                _homeData.value = buildHomeData()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to load home screen data", error)
            }
        }
    }

    private suspend fun buildHomeData(): HomeData {
        val selected = getSelectServer()
        val favorites = _favorites.value
        val subscriptions = MmkvManager.decodeSubscriptions().mapNotNull { cache ->
            currentCoroutineContext().ensureActive()
            val guids = MmkvManager.decodeServerList(cache.guid)
            val item = cache.subscription
            if (item.url.isBlank() && guids.isEmpty()) return@mapNotNull null
            HomeSubscription(
                id = cache.guid,
                name = HomeLogic.displayName(item.remarks, item.usageInfo?.title),
                serverCount = guids.size,
                usage = item.usageInfo,
                canUpdate = item.url.isNotBlank() && item.enabled,
                hasLink = item.url.isNotBlank(),
                preview = HomeLogic.previewGuids(favoritesFirst(guids, favorites), selected).mapNotNull(::homeServer),
            )
        }
        return HomeData(
            totalServers = MmkvManager.decodeAllServerList().size,
            selected = selected?.let(::homeServer),
            subscriptions = subscriptions.sortedByDescending { sub -> sub.preview.any { it.guid == selected } },
        )
    }

    private fun favoritesFirst(guids: List<String>, favorites: Set<String>): List<String> {
        if (favorites.isEmpty()) return guids
        val (first, others) = guids.partition { guid ->
            decodeServerConfig(guid)?.let { ServersLogic.favoriteKey(it.subscriptionId, it.remarks) in favorites } == true
        }
        return first + others
    }

    private fun homeServer(guid: String): HomeServer? {
        val profile = decodeServerConfig(guid) ?: return null
        val delayMillis = decodeAffiliationInfo(guid)?.testDelayMillis ?: 0L
        return HomeServer(
            guid = guid,
            name = HomeLogic.nameWithoutFlag(profile.remarks),
            flag = HomeLogic.leadingFlag(profile.remarks),
            protocol = protocolLabel(guid, profile, delayMillis),
            delayMillis = delayMillis,
            favorite = ServersLogic.favoriteKey(profile.subscriptionId, profile.remarks) in _favorites.value,
        )
    }

    /** "VLESS, Reality" where it can be told, otherwise the type the server list shows. */
    private fun protocolLabel(guid: String, profile: ProfileItem, delayMillis: Long): String {
        return HomeLogic.describeOutbounds(outboundsOf(guid, profile))
            ?: buildServerRowUiModel(ServersCache(guid, profile, delayMillis), "").typeDescription
    }

    /** The stored profile behind a home screen row, for its share and edit menu. */
    internal suspend fun serverProfile(guid: String): ProfileItem? = withContext(ioDispatcher) {
        decodeServerConfig(guid)
    }

    /** Seconds the connection has been up, from the start time the service recorded. */
    internal suspend fun connectionStartedAt(): Long = withContext(ioDispatcher) {
        MmkvManager.decodeSettingsLong(AppConfig.CACHE_CONNECTED_AT, 0L)
    }

    internal fun connectedSeconds(startedAtMillis: Long): Long? =
        HomeLogic.connectedSeconds(startedAtMillis, SystemClock.elapsedRealtime())

    /** Tests every server of one group, after it has been loaded as the current group. */
    private fun testGroup(groupId: String) {
        subscriptionIdChanged(groupId)
        val load = selectedGroupLoadJob
        viewModelScope.launch {
            load?.join()
            if (uiState.value.selectedGroupId == groupId) testAllRealPing()
        }
    }

    // ---------- First launch ----------
    /** The server chosen by the first import, to be replaced by the fastest once tested. */
    private var autoPickedGuid: String? = null

    private fun importFromWelcome(text: String) {
        val link = text.trim()
        welcomeJob?.cancel()
        _welcomeState.value = WelcomeState.Loading
        welcomeJob = viewModelScope.launch(ioDispatcher) {
            // The importer blocks and cannot be interrupted, so a retry waits for its cleanup.
            welcomeMutex.withLock {
                ensureActive()
                val before = MmkvManager.decodeSubscriptions().mapTo(HashSet()) { it.guid }
                var keep = false
                try {
                    val result = runWelcomeImport(link)
                    ensureActive()
                    if (result is WelcomeState.Done) {
                        val autoPicked = selectFirstServerIfNone()
                        keep = true
                        val shown = setupGroupTab(forceRefresh = true)
                        if (autoPicked != null) testAndPickFastest(autoPicked, shown)
                    }
                    _welcomeState.value = result
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // The text may hold credentials, so it is never logged.
                    LogUtil.e(AppConfig.TAG, "First launch import failed", error)
                    _welcomeState.value = WelcomeState.Failed(ImportFailure.NOTHING_FOUND)
                } finally {
                    if (!keep) removeUnfinishedSubscriptions(before, onlyEmpty = isActive)
                }
            }
        }
    }

    private fun runWelcomeImport(link: String): WelcomeState {
        val existing = MmkvManager.decodeSubscriptions().firstOrNull { it.subscription.url == link }
        if (existing != null) {
            if (MmkvManager.decodeServerList(existing.guid).isNotEmpty()) {
                return WelcomeState.Failed(ImportFailure.ALREADY_ADDED)
            }
            // The importer skips a known link, so an earlier empty one is updated in place.
            val update = AngConfigManager.updateConfigViaSub(existing)
            return if (update.configCount > 0) WelcomeState.Done(update.configCount)
            else WelcomeState.Failed(ImportFailure.NO_SERVERS_RECEIVED)
        }
        val before = MmkvManager.decodeSubscriptions().mapTo(HashSet()) { it.guid }
        val (count, countSub) = importBatchConfigFromText(link, "", true)
        // The importer also updates older subscriptions, so only the new ones are counted.
        val newSubscriptionSizes = MmkvManager.decodeSubscriptions()
            .filter { it.guid !in before }
            .map { MmkvManager.decodeServerList(it.guid).size }
        val added = HomeLogic.importedCount(count, newSubscriptionSizes)
        return when {
            added > 0 -> WelcomeState.Done(added)
            countSub > 0 -> WelcomeState.Failed(ImportFailure.NO_SERVERS_RECEIVED)
            else -> WelcomeState.Failed(ImportFailure.NOTHING_FOUND)
        }
    }

    /** @return the server picked here, or null when the person already had one. */
    private fun selectFirstServerIfNone(): String? {
        val selected = getSelectServer()
        if (selected != null && decodeServerConfig(selected) != null) return null
        val first = MmkvManager.decodeAllServerList().firstOrNull() ?: return null
        setSelectServer(first)
        return first
    }

    /** The first server of a list is often slow or dead, so the fresh list is tested once. */
    private fun testAndPickFastest(autoPicked: String, shown: Job) {
        viewModelScope.launch {
            shown.join()
            autoPickedGuid = autoPicked
            testAllRealPing()
        }
    }

    /** Leaves alone a choice the person has made meanwhile, and a connection already running. */
    private fun pickFastestServer(autoPicked: String) {
        if (uiState.value.isRunning || getSelectServer() != autoPicked) return
        val fastest = MmkvManager.decodeAllServerList()
            .mapNotNull { guid ->
                val delay = decodeAffiliationInfo(guid)?.testDelayMillis ?: 0L
                if (delay > 0L) guid to delay else null
            }
            .minByOrNull { it.second }
            ?.first ?: return
        updateSelectedGuid(fastest)
    }

    /** Drops what a failed or cancelled attempt added, so the same link can be tried again. */
    private fun removeUnfinishedSubscriptions(before: Set<String>, onlyEmpty: Boolean) {
        MmkvManager.decodeSubscriptions()
            .filter { it.guid !in before }
            .filter { !onlyEmpty || MmkvManager.decodeServerList(it.guid).isEmpty() }
            .forEach { MmkvManager.removeSubscription(it.guid) }
        setupGroupTab(forceRefresh = true)
    }

    internal fun resetWelcome() {
        welcomeJob?.cancel()
        welcomeJob = null
        _welcomeState.value = WelcomeState.Idle
    }

    // ---------- Running state ----------
    /** Call before restarting a running service on another server, so the screen shows a switch. */
    internal fun onServerSwitchRequested() {
        if (!uiState.value.isRunning && !_isSwitching.value) return
        switchTimeoutJob?.cancel()
        _isSwitching.value = true
        switchTimeoutJob = viewModelScope.launch {
            delay(CONNECT_TIMEOUT_MS)
            _isSwitching.value = false
        }
    }

    private fun endServerSwitch() {
        switchTimeoutJob?.cancel()
        _isSwitching.value = false
    }

    internal fun onStartRequested() {
        connectTimeoutJob?.cancel()
        _uiState.update { it.copy(isConnecting = true) }
        // A start that dies without a reply must not leave the button spinning.
        connectTimeoutJob = viewModelScope.launch {
            delay(CONNECT_TIMEOUT_MS)
            _uiState.update { it.copy(isConnecting = false) }
        }
    }

    private fun updateRunningState(running: Boolean, clearTestingText: Boolean = true) {
        if (!running || clearTestingText) testRequests.invalidateCurrent()
        connectTimeoutJob?.cancel()
        if (!running) _speed.value = null
        _uiState.update { state ->
            state.copy(
                isRunning = running,
                isConnecting = false,
                isTesting = testRequests.isTesting,
                status = if (!clearTestingText && state.isRunning == running) state.status
                else if (running) MainStatus.Connected else MainStatus.Disconnected
            )
        }
    }

    override fun onCleared() {
        setupGroupJob?.cancel()
        preloadJob?.cancel()
        selectedGroupLoadJob?.cancel()
        reloadJob?.cancel()
        filterJob?.cancel()
        cancelAllPing()
        unregisterServiceReceiver()
        super.onCleared()
    }

    // ---------- Encapsulated Storage Helpers ----------
    private fun getSelectedSubscriptionId(): String =
        MmkvManager.decodeSettingsString(AppConfig.CACHE_SUBSCRIPTION_ID, "").orEmpty()

    private fun setSelectedSubscriptionId(id: String) {
        MmkvManager.encodeSettings(AppConfig.CACHE_SUBSCRIPTION_ID, id)
    }

    private fun getSelectServer(): String? =
        MmkvManager.getSelectServer()

    private fun setSelectServer(guid: String) {
        MmkvManager.setSelectServer(guid)
    }

    private fun getConfirmRemove(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, true)

    private fun getDoubleColumnDisplay(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DOUBLE_COLUMN_DISPLAY, false)

    private fun getServerSort(): ServerSort =
        ServerSort.fromValue(MmkvManager.decodeSettingsString(AppConfig.PREF_SERVER_SORT))

    private fun decodeServerConfig(guid: String): ProfileItem? =
        MmkvManager.decodeServerConfig(guid)

    private fun decodeAffiliationInfo(guid: String): ServerAffiliationInfo? =
        MmkvManager.decodeServerAffiliationInfo(guid)

    private fun decodeSubscription(id: String) =
        MmkvManager.decodeSubscription(id)

    private fun removeServer(guid: String) =
        MmkvManager.removeServer(guid)

    private fun removeAllServer(): Int =
        MmkvManager.removeAllServer()

    private fun removeInvalidServer(guid: String): Int =
        MmkvManager.removeInvalidServer(guid)

    private fun moveServerInGroup(groupId: String, fromGuid: String, toGuid: String) =
        MmkvManager.moveServerInGroup(groupId, fromGuid, toGuid)

    private fun clearAllTestDelayResults(guids: List<String>) =
        MmkvManager.clearAllTestDelayResults(guids)

    private fun getSubsList(): List<String> =
        MmkvManager.decodeSubsList()

    private fun initAssets() {
        SettingsManager.initAssets(app, app.assets)
    }

    private fun syncSubscriptions() {
        SubscriptionUpdater.sync(app)
    }

    private fun getSubscriptions(): List<SubscriptionCache> {
        val result = mutableListOf<SubscriptionCache>()
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_GROUP_ALL_DISPLAY)) {
            result += SubscriptionCache(
                guid = "",
                subscription = SubscriptionItem().apply {
                    remarks = getString(R.string.filter_config_all)
                }
            )
        }
        result += MmkvManager.decodeSubscriptions()
        return result
    }

    private fun getServerGuidList(groupId: String): List<String> =
        if (groupId.isEmpty()) {
            MmkvManager.decodeAllServerList()
        } else {
            MmkvManager.decodeServerList(groupId)
        }

    private fun removeInvalidServersInGroup(groupId: String): Int =
        if (groupId.isEmpty()) {
            MmkvManager.removeInvalidServer("")
        } else {
            getServerGuidList(groupId).sumOf { MmkvManager.removeInvalidServer(it) }
        }

    private fun sortByTestResultsForSub(subId: String) {
        AngConfigManager.sortByTestResultsForSub(subId)
    }

    private fun importBatchConfigFromText(
        server: String?,
        subscriptionId: String,
        updateUI: Boolean
    ): Pair<Int, Int> = AngConfigManager.importBatchConfig(server, subscriptionId, updateUI)



    private fun shareNonCustomConfigsToClipboard(guids: List<String>): Int =
        AngConfigManager.shareNonCustomConfigsToClipboard(app, guids)

    private fun share2QRCode(guid: String): Bitmap? =
        AngConfigManager.share2QRCode(guid)

    private fun sendMsg2TestService(msg: TestServiceMessage, requestId: String? = null) {
        MessageHelper.sendMsg2TestService(app, msg, requestId)
    }

    private fun cancelAllPingService() {
        sendMsg2TestService(
            TestServiceMessage(key = AppConfig.MSG_MEASURE_CONFIG_CANCEL)
        )
    }

    private fun testCurrentServerRealPingService(requestId: String) {
        MessageHelper.sendMsg2ServiceForResult(app, AppConfig.MSG_MEASURE_DELAY, requestId) { handled ->
            if (!handled) {
                viewModelScope.launch {
                    _uiState.update { it.copy(isTesting = false) }
                }
            }
        }
    }

    // ---------- Factory ----------
    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(application, extras.createSavedStateHandle()) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private companion object {
        const val SEARCH_QUERY_KEY = "main_search_query"
        const val TEST_RESULT_FLUSH_INTERVAL_MS = 500L
        const val CONNECT_TIMEOUT_MS = 20_000L
        /** Shortest and longest times the update animation of a subscription card runs. */
        const val MIN_REFRESH_MS = 900L
        const val SERVICE_UPDATE_TIMEOUT_MS = 60_000L
        /** How long the check mark and the arriving rows stay. */
        const val REFRESH_DONE_MS = 1_800L
    }
}
