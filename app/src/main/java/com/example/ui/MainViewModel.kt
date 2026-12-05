package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiOptimizerRepository
import com.example.ai.OfflineAiAssistantEngine
import com.example.ai.VoiceAssistantController
import com.example.ai.VoiceUiState
import com.example.data.AppAndFileInspector
import com.example.data.BackgroundProcessEntry
import com.example.data.BatterySnapshot
import com.example.data.CacheCategoryItem
import com.example.data.ConnectivityMonitor
import com.example.data.DailyCleaningBar
import com.example.data.DefaultHandlerEntry
import com.example.data.DeviceTelemetryRepository
import com.example.data.DuplicateGroup
import com.example.data.InstalledAppEntry
import com.example.data.OptimizationResult
import com.example.data.PendingRestartAudit
import com.example.data.PersistedChatRecord
import com.example.data.PhotoEntry
import com.example.data.PreferencesRepository
import com.example.data.RamSnapshot
import com.example.data.RestartOptimizationReport
import com.example.data.SafScannedFile
import com.example.data.ScanPhase
import com.example.data.ScanSummary
import com.example.data.StorageSnapshot
import com.example.data.UserCleanerPreferences
import com.example.data.formatBytes
import com.example.service.CleaningMode
import com.example.service.CleaningOrchestrator
import com.example.service.CleaningPromptPreference
import com.example.service.CleaningSessionState
import com.example.service.OneFindAccessibilityService
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainViewModel"

data class DeviceUiState(
    val storage: StorageSnapshot = StorageSnapshot(),
    val ram: RamSnapshot = RamSnapshot(),
    val ramHistory: List<Float> = emptyList(),
    val battery: BatterySnapshot = BatterySnapshot(),
    val cacheCategories: List<CacheCategoryItem> = emptyList(),
    val scanPhase: ScanPhase = ScanPhase.IDLE,
    val scanProgress: Float = 0f,
    val scanSummary: ScanSummary = ScanSummary(),
    val lastCleanupMessage: String? = null,
    val isCleaning: Boolean = false,
    val isOptimizingRam: Boolean = false,
    val lastRamOptimization: OptimizationResult? = null,
    val backgroundProcesses: List<BackgroundProcessEntry> = emptyList(),
    val isLoadingBackgroundApps: Boolean = false,
    val showRestartConfirmDialog: Boolean = false,
    val restartNoticeMessage: String? = null,
    val safScannedFiles: List<SafScannedFile> = emptyList(),
    val safFolderName: String? = null,
    val isScanningSaf: Boolean = false,
    val safStatusMessage: String? = null,
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val largeCacheOnly: Boolean = false,
    val showOnlyCachedApps: Boolean = true,
    val selectedAppGroup: String = "All",
    val defaultHandlers: List<DefaultHandlerEntry> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isFindingDuplicates: Boolean = false,
    val photoEntries: List<PhotoEntry> = emptyList(),
    val isScanningPhotos: Boolean = false,
    val preferences: UserCleanerPreferences = UserCleanerPreferences(),
    val weeklyBars: List<DailyCleaningBar> = emptyList(),
    val cleaningSession: CleaningSessionState = CleaningSessionState(),
    val lastFinalReport: CleaningSessionState? = null,
    val showCleaningModeDialog: Boolean = false,
    val showAccessibilityConsentDialog: Boolean = false,
    val activeAiMode: AiMode = AiMode.ONLINE,
    val isNetworkConnected: Boolean = true,
    val offlineChatMessages: List<ChatMessage> = AiChatDefaults.offlineWelcome(),
    val onlineChatMessages: List<ChatMessage> = AiChatDefaults.onlineWelcome(),
    val onlineWebSearchEnabled: Boolean = true,
    val pendingAttachment: AiAttachment? = null,
    val voiceState: VoiceUiState = VoiceUiState(),
    val isVoiceRepliesEnabled: Boolean = false,
    val aiAssistantState: AiAssistantUiState = AiAssistantUiState.Idle,
    val storageAuditState: StorageAuditUiState = StorageAuditUiState.Idle
) {
    val chatMessages: List<ChatMessage>
        get() = if (activeAiMode == AiMode.OFFLINE) offlineChatMessages else onlineChatMessages

    val totalInstalledCacheBytes: Long
        get() = installedApps.sumOf { it.cacheBytes }

    val selectedInstalledApps: List<InstalledAppEntry>
        get() = installedApps.filter { it.isSelected }

    val selectedInstalledCacheBytes: Long
        get() = selectedInstalledApps.sumOf { it.cacheBytes }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryRepo = DeviceTelemetryRepository(application)
    private val appInspector = AppAndFileInspector(application)
    private val prefsRepo = PreferencesRepository(application)
    private val connectivityMonitor = ConnectivityMonitor(application)
    private val aiRepo = AiOptimizerRepository()
    private val offlineAiEngine = OfflineAiAssistantEngine()
    private val voiceController = VoiceAssistantController(application)

    private val onlineChatHistory = mutableListOf<Content>()
    private var hasHydratedSavedChats = false
    private var hasUserChosenAiMode = false
    private var pendingAutoCleanAfterAccessibility = false

    private val _uiState = MutableStateFlow(
        DeviceUiState(
            isNetworkConnected = connectivityMonitor.isCurrentlyConnected(),
            activeAiMode = if (connectivityMonitor.isCurrentlyConnected()) AiMode.ONLINE else AiMode.OFFLINE
        )
    )
    val uiState: StateFlow<DeviceUiState> = _uiState.asStateFlow()

    init {
        refreshAllMetrics()
        refreshInstalledApps()
        refreshBackgroundApps()
        refreshDefaultHandlers()
        observeBatteryUpdates()
        observePreferences()
        observeCleaningSession()
        observeConnectivity()
        observeVoiceState()
        startRamMonitorLoop()
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            connectivityMonitor.observeConnectivity().collect { connected ->
                _uiState.update { state ->
                    val autoMode = if (!hasUserChosenAiMode && !connected && state.aiAssistantState is AiAssistantUiState.Idle) {
                        AiMode.OFFLINE
                    } else {
                        state.activeAiMode
                    }
                    state.copy(
                        isNetworkConnected = connected,
                        activeAiMode = autoMode
                    )
                }
            }
        }
    }

    private fun observeVoiceState() {
        viewModelScope.launch {
            voiceController.voiceState.collect { vState ->
                _uiState.update { it.copy(voiceState = vState) }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                val bars = prefsRepo.buildWeeklyBars(prefs.cleaningHistory)
                _uiState.update { state ->
                    if (!hasHydratedSavedChats) {
                        hasHydratedSavedChats = true
                        val restoredOffline = if (prefs.offlineChatHistory.isNotEmpty()) {
                            prefs.offlineChatHistory.map { rec ->
                                ChatMessage(
                                    id = rec.id,
                                    isUser = rec.isUser,
                                    text = rec.text,
                                    mode = AiMode.OFFLINE,
                                    attachmentLabel = rec.attachmentLabel
                                )
                            }
                        } else {
                            state.offlineChatMessages
                        }
                        val restoredOnline = if (prefs.onlineChatHistory.isNotEmpty()) {
                            onlineChatHistory.clear()
                            prefs.onlineChatHistory.forEach { rec ->
                                onlineChatHistory.add(
                                    content(if (rec.isUser) "user" else "model") { text(rec.text) }
                                )
                            }
                            prefs.onlineChatHistory.map { rec ->
                                ChatMessage(
                                    id = rec.id,
                                    isUser = rec.isUser,
                                    text = rec.text,
                                    mode = AiMode.ONLINE,
                                    attachmentLabel = rec.attachmentLabel
                                )
                            }
                        } else {
                            state.onlineChatMessages
                        }
                        state.copy(
                            preferences = prefs,
                            weeklyBars = bars,
                            offlineChatMessages = restoredOffline,
                            onlineChatMessages = restoredOnline
                        )
                    } else {
                        state.copy(preferences = prefs, weeklyBars = bars)
                    }
                }
                checkPendingRestartAuditCompletion(prefs.pendingRestartAudit)
            }
        }
    }

    private fun observeCleaningSession() {
        viewModelScope.launch {
            var lastRecordedDone = false
            CleaningOrchestrator.session.collect { session ->
                _uiState.update { state ->
                    val updatedReport = if (session.isFinished || (session.wasCancelled && session.completedCount > 0)) {
                        session
                    } else {
                        state.lastFinalReport
                    }
                    state.copy(
                        cleaningSession = session,
                        lastFinalReport = updatedReport
                    )
                }
                val isSessionEnded = session.isFinished || (session.wasCancelled && session.completedCount > 0)
                if (isSessionEnded && !lastRecordedDone) {
                    lastRecordedDone = true
                    if (session.cleanedBytesTotal > 0L || session.completedCount > 0) {
                        prefsRepo.recordCleaningSession(
                            bytesFreed = session.cleanedBytesTotal,
                            itemsCount = session.completedCount,
                            label = "Smart Cache (${session.mode.name.lowercase()})"
                        )
                    }
                    delay(350L)
                    refreshInstalledApps()
                    refreshAllMetrics()
                } else if (session.isActive) {
                    lastRecordedDone = false
                }
            }
        }
    }

    private fun startRamMonitorLoop() {
        viewModelScope.launch {
            while (isActive) {
                val ram = telemetryRepo.getRamSnapshot()
                _uiState.update { state ->
                    val updatedHistory = (state.ramHistory + ram.usedPercent).takeLast(20)
                    state.copy(ram = ram, ramHistory = updatedHistory)
                }
                delay(3000L)
            }
        }
    }

    private fun observeBatteryUpdates() {
        viewModelScope.launch {
            telemetryRepo.observeBattery().collect { battery ->
                _uiState.update { state ->
                    val summary = telemetryRepo.computeHealthScore(state.storage, state.ram, battery)
                    state.copy(battery = battery, scanSummary = summary)
                }
            }
        }
    }

    fun refreshPermissionsStatus() {
        val usageGranted = appInspector.hasUsageStatsPermission()
        val accEnabled = OneFindAccessibilityService.isEnabled(getApplication())
        val previousUsage = _uiState.value.hasUsageAccess
        _uiState.update {
            it.copy(
                hasUsageAccess = usageGranted,
                isAccessibilityEnabled = accEnabled
            )
        }
        if (usageGranted && !previousUsage) {
            refreshInstalledApps()
        }
        if (accEnabled && pendingAutoCleanAfterAccessibility) {
            pendingAutoCleanAfterAccessibility = false
            _uiState.update { it.copy(showAccessibilityConsentDialog = false) }
            launchCleaningSession(CleaningMode.AUTOMATIC, _uiState.value.preferences.turboMode)
        }
    }

    fun refreshAllMetrics() {
        viewModelScope.launch {
            val storage = telemetryRepo.getStorageSnapshot()
            val ram = telemetryRepo.getRamSnapshot()
            val battery = telemetryRepo.getCurrentBatterySnapshot()
            val categories = telemetryRepo.getCacheCategories()
            val summary = telemetryRepo.computeHealthScore(storage, ram, battery)
            val usageGranted = appInspector.hasUsageStatsPermission()
            val accEnabled = OneFindAccessibilityService.isEnabled(getApplication())
            _uiState.update {
                it.copy(
                    storage = storage,
                    ram = ram,
                    ramHistory = (it.ramHistory + ram.usedPercent).takeLast(20),
                    battery = battery,
                    cacheCategories = categories,
                    scanSummary = summary,
                    hasUsageAccess = usageGranted,
                    isAccessibilityEnabled = accEnabled
                )
            }
            refreshBackgroundApps()
            checkPendingRestartAuditCompletion(_uiState.value.preferences.pendingRestartAudit)
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val usageGranted = appInspector.hasUsageStatsPermission()
            val accEnabled = OneFindAccessibilityService.isEnabled(getApplication())
            val apps = appInspector.loadInstalledApps()
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    isLoadingApps = false,
                    hasUsageAccess = usageGranted,
                    isAccessibilityEnabled = accEnabled
                )
            }
        }
    }

    fun refreshDefaultHandlers() {
        viewModelScope.launch {
            val handlers = appInspector.loadDefaultHandlers()
            _uiState.update { it.copy(defaultHandlers = handlers) }
        }
    }

    fun runOneTapScan() {
        if (_uiState.value.scanPhase != ScanPhase.IDLE &&
            _uiState.value.scanPhase != ScanPhase.COMPLETED
        ) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scanPhase = ScanPhase.SCANNING_CACHE,
                    scanProgress = 0.22f,
                    lastCleanupMessage = null
                )
            }
            val categories = telemetryRepo.getCacheCategories()
            val apps = appInspector.loadInstalledApps()
            delay(320)

            _uiState.update {
                it.copy(
                    scanPhase = ScanPhase.SCANNING_RAM,
                    scanProgress = 0.48f,
                    cacheCategories = categories,
                    installedApps = apps
                )
            }
            val ram = telemetryRepo.getRamSnapshot()
            delay(320)

            _uiState.update {
                it.copy(
                    scanPhase = ScanPhase.SCANNING_BATTERY,
                    scanProgress = 0.74f,
                    ram = ram
                )
            }
            val battery = telemetryRepo.getCurrentBatterySnapshot()
            delay(280)

            _uiState.update {
                it.copy(
                    scanPhase = ScanPhase.SCANNING_STORAGE,
                    scanProgress = 0.94f,
                    battery = battery
                )
            }
            val storage = telemetryRepo.getStorageSnapshot()
            val summary = telemetryRepo.computeHealthScore(storage, ram, battery)
            delay(220)

            _uiState.update {
                it.copy(
                    storage = storage,
                    ram = ram,
                    battery = battery,
                    cacheCategories = categories,
                    installedApps = apps,
                    scanSummary = summary,
                    scanPhase = ScanPhase.COMPLETED,
                    scanProgress = 1f
                )
            }
        }
    }

    fun toggleAppSelection(packageName: String) {
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map { app ->
                    if (app.packageName == packageName) app.copy(isSelected = !app.isSelected) else app
                }
            )
        }
    }

    fun selectAllApps(largeCacheOnly: Boolean) {
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map { app ->
                    val matches = !largeCacheOnly || app.isLargeCache
                    if (matches) app.copy(isSelected = true) else app
                }
            )
        }
    }

    fun unselectAllApps() {
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map { it.copy(isSelected = false) }
            )
        }
    }

    fun selectOnlyPackages(packages: List<String>) {
        val packageSet = packages.toSet()
        _uiState.update { state ->
            state.copy(
                largeCacheOnly = false,
                installedApps = state.installedApps.map { app ->
                    app.copy(isSelected = app.packageName in packageSet)
                }
            )
        }
    }

    fun setLargeCacheOnly(enabled: Boolean) {
        _uiState.update { it.copy(largeCacheOnly = enabled) }
    }

    fun setShowOnlyCachedApps(enabled: Boolean) {
        _uiState.update { it.copy(showOnlyCachedApps = enabled, largeCacheOnly = false) }
    }

    fun selectAllMatchingApps(appsToSelect: Set<String>) {
        _uiState.update { state ->
            state.copy(
                installedApps = state.installedApps.map { app ->
                    if (app.packageName in appsToSelect) app.copy(isSelected = true) else app
                }
            )
        }
    }

    fun openCleaningModeOptions() {
        _uiState.update { it.copy(showCleaningModeDialog = true) }
    }

    fun setSelectedAppGroup(group: String) {
        _uiState.update { it.copy(selectedAppGroup = group) }
    }

    fun requestStartCacheCleaning() {
        val selected = _uiState.value.selectedInstalledApps
        if (selected.isEmpty()) {
            _uiState.update { it.copy(lastCleanupMessage = "Select at least one app to clean.") }
            return
        }
        val prefs = _uiState.value.preferences
        if (prefs.promptPreference == CleaningPromptPreference.ASK_EVERY_TIME) {
            _uiState.update { it.copy(showCleaningModeDialog = true) }
        } else {
            launchCleaningSession(prefs.preferredMode, prefs.turboMode)
        }
    }

    fun confirmCleaningModeDialog(
        mode: CleaningMode,
        turboMode: Boolean,
        promptPreference: CleaningPromptPreference
    ) {
        _uiState.update { it.copy(showCleaningModeDialog = false) }
        viewModelScope.launch {
            prefsRepo.updateCleaningPreferences(promptPreference, mode, turboMode)
        }
        launchCleaningSession(mode, turboMode)
    }

    fun dismissCleaningModeDialog() {
        _uiState.update { it.copy(showCleaningModeDialog = false) }
    }

    private fun launchCleaningSession(mode: CleaningMode, turboMode: Boolean) {
        val selected = _uiState.value.selectedInstalledApps
        if (selected.isEmpty()) return

        if (mode == CleaningMode.AUTOMATIC && !OneFindAccessibilityService.isEnabled(getApplication())) {
            pendingAutoCleanAfterAccessibility = true
            _uiState.update { it.copy(showAccessibilityConsentDialog = true) }
            return
        }

        pendingAutoCleanAfterAccessibility = false
        CleaningOrchestrator.startSession(
            packages = selected.map { it.packageName },
            appNames = selected.map { it.appName },
            cacheBytesList = selected.map { it.cacheBytes },
            mode = mode,
            turboMode = turboMode
        )
    }

    fun dismissAccessibilityConsentDialog(cancelPending: Boolean = true) {
        if (cancelPending) {
            pendingAutoCleanAfterAccessibility = false
        }
        _uiState.update { it.copy(showAccessibilityConsentDialog = false) }
    }

    fun startManualFallbackFromConsent() {
        pendingAutoCleanAfterAccessibility = false
        _uiState.update { it.copy(showAccessibilityConsentDialog = false) }
        launchCleaningSession(CleaningMode.MANUAL, _uiState.value.preferences.turboMode)
    }

    fun advanceManualCleaningStep() {
        CleaningOrchestrator.advanceToNext(com.example.service.CleanedAppStatus.MANUAL_DONE)
    }

    fun cancelCleaningSession() {
        pendingAutoCleanAfterAccessibility = false
        CleaningOrchestrator.cancelSession()
    }

    fun dismissCleaningProgressWindow() {
        CleaningOrchestrator.resetSession()
    }

    fun toggleCacheCategory(id: String) {
        _uiState.update { state ->
            state.copy(
                cacheCategories = state.cacheCategories.map { item ->
                    if (item.id == id) item.copy(isSelected = !item.isSelected) else item
                }
            )
        }
    }

    fun cleanSelectedCaches() {
        viewModelScope.launch {
            val selectedTypes = _uiState.value.cacheCategories
                .filter { it.isSelected }
                .map { it.categoryType }
                .toSet()

            if (selectedTypes.isEmpty()) {
                _uiState.update { it.copy(lastCleanupMessage = "Select at least one category to clean.") }
                return@launch
            }

            _uiState.update { it.copy(isCleaning = true, lastCleanupMessage = null) }
            val freed = telemetryRepo.cleanCacheCategories(selectedTypes)
            if (freed > 0L) {
                prefsRepo.recordCleaningSession(
                    bytesFreed = freed,
                    itemsCount = selectedTypes.size,
                    label = "Junk & App Sandbox"
                )
            }
            val storage = telemetryRepo.getStorageSnapshot()
            val categories = telemetryRepo.getCacheCategories()
            val ram = telemetryRepo.getRamSnapshot()
            val summary = telemetryRepo.computeHealthScore(storage, ram, _uiState.value.battery)

            val msg = if (freed > 0L) {
                "Cleaned ${formatBytes(freed)} of junk & app sandbox cache."
            } else {
                "Sandbox caches are already spotless (0 B residual)."
            }

            _uiState.update {
                it.copy(
                    isCleaning = false,
                    storage = storage,
                    cacheCategories = categories,
                    ram = ram,
                    scanSummary = summary,
                    lastCleanupMessage = msg
                )
            }
        }
    }

    fun refreshBackgroundApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBackgroundApps = true) }
            val hasUsage = appInspector.hasUsageStatsPermission()
            val apps = telemetryRepo.loadRunningBackgroundApps(hasUsage)
            _uiState.update {
                it.copy(
                    backgroundProcesses = apps,
                    isLoadingBackgroundApps = false,
                    hasUsageAccess = hasUsage
                )
            }
        }
    }

    fun stopBackgroundApp(packageName: String) {
        viewModelScope.launch {
            val beforeRam = telemetryRepo.getRamSnapshot()
            val stopped = telemetryRepo.killBackgroundProcess(packageName)
            delay(180L)
            val afterRam = telemetryRepo.getRamSnapshot()
            val hasUsage = appInspector.hasUsageStatsPermission()
            val refreshedApps = telemetryRepo.loadRunningBackgroundApps(hasUsage)
            val delta = (afterRam.availableRamBytes - beforeRam.availableRamBytes).coerceAtLeast(0L)
            val msg = if (stopped) {
                if (delta > 0L) {
                    "Stopped eligible background process ($packageName) • ${formatBytes(delta)} delta."
                } else {
                    "Requested background stop for $packageName. Android retains cached pages until needed."
                }
            } else {
                "Unable to stop protected or foreground process."
            }
            _uiState.update {
                it.copy(
                    ram = afterRam,
                    ramHistory = (it.ramHistory + afterRam.usedPercent).takeLast(20),
                    backgroundProcesses = refreshedApps,
                    restartNoticeMessage = msg
                )
            }
        }
    }

    fun optimizeRam() {
        viewModelScope.launch {
            _uiState.update { it.copy(isOptimizingRam = true, restartNoticeMessage = null) }
            delay(350)
            val eligiblePackages = _uiState.value.backgroundProcesses
                .filter { !it.isSystemEssential }
                .map { it.packageName }
            val result = telemetryRepo.optimizeMemory(eligiblePackages)
            if (result.bytesFreed > 0L) {
                prefsRepo.recordCleaningSession(
                    bytesFreed = result.bytesFreed,
                    itemsCount = maxOf(1, result.closedProcessesCount),
                    label = "RAM Optimization"
                )
            }
            val ram = telemetryRepo.getRamSnapshot()
            val storage = telemetryRepo.getStorageSnapshot()
            val hasUsage = appInspector.hasUsageStatsPermission()
            val refreshedApps = telemetryRepo.loadRunningBackgroundApps(hasUsage)
            val summary = telemetryRepo.computeHealthScore(storage, ram, _uiState.value.battery)

            _uiState.update {
                it.copy(
                    isOptimizingRam = false,
                    ram = ram,
                    ramHistory = (it.ramHistory + ram.usedPercent).takeLast(20),
                    storage = storage,
                    backgroundProcesses = refreshedApps,
                    scanSummary = summary,
                    lastRamOptimization = result
                )
            }
        }
    }

    fun requestRestartPhone() {
        _uiState.update { it.copy(showRestartConfirmDialog = true, restartNoticeMessage = null) }
    }

    fun cancelRestartDialog() {
        _uiState.update { it.copy(showRestartConfirmDialog = false) }
    }

    fun dismissRestartNotice() {
        _uiState.update { it.copy(restartNoticeMessage = null) }
    }

    fun cancelPendingRestart() {
        viewModelScope.launch {
            prefsRepo.clearPendingRestartAudit()
            _uiState.update {
                it.copy(
                    showRestartConfirmDialog = false,
                    restartNoticeMessage = "Pending restart optimization audit cancelled."
                )
            }
        }
    }

    fun confirmRestartAndOptimize(onRequireAccessibilityPermission: () -> Unit) {
        val accEnabled = OneFindAccessibilityService.isEnabled(getApplication())
        if (!accEnabled) {
            _uiState.update {
                it.copy(
                    showRestartConfirmDialog = false,
                    isAccessibilityEnabled = false,
                    restartNoticeMessage = "Enable One Find Clear Accessibility Service so it can open Android's system Power/Restart menu safely."
                )
            }
            onRequireAccessibilityPermission()
            return
        }

        viewModelScope.launch {
            val beforeRam = telemetryRepo.getRamSnapshot()
            val audit = PendingRestartAudit(
                beforeUsedBytes = beforeRam.usedRamBytes,
                beforeAvailableBytes = beforeRam.availableRamBytes,
                beforeTotalBytes = beforeRam.totalRamBytes,
                beforeUsedPercent = beforeRam.usedPercent,
                bootUptimeAtTriggerMs = SystemClock.elapsedRealtime(),
                triggeredAtMillis = System.currentTimeMillis()
            )
            prefsRepo.savePendingRestartAudit(audit)
            _uiState.update { it.copy(showRestartConfirmDialog = false) }

            val opened = OneFindAccessibilityService.openSystemPowerMenu()
            if (!opened) {
                _uiState.update {
                    it.copy(
                        restartNoticeMessage = "Could not open Power Menu automatically. Re-enable Accessibility Service or hold your device Power button to Restart."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        restartNoticeMessage = "System Power Menu opened. Tap Restart to complete Reboot & Optimize — RAM before/after will appear after reboot."
                    )
                }
            }
        }
    }

    private suspend fun checkPendingRestartAuditCompletion(pending: PendingRestartAudit?) {
        if (pending == null) return
        val currentUptimeMs = SystemClock.elapsedRealtime()
        // If elapsedRealtime wrapped below the recorded trigger uptime, the device genuinely rebooted.
        if (currentUptimeMs < pending.bootUptimeAtTriggerMs) {
            val afterRam = telemetryRepo.getRamSnapshot()
            val report = RestartOptimizationReport(
                beforeUsedBytes = pending.beforeUsedBytes,
                beforeAvailableBytes = pending.beforeAvailableBytes,
                beforeTotalBytes = pending.beforeTotalBytes,
                beforeUsedPercent = pending.beforeUsedPercent,
                afterUsedBytes = afterRam.usedRamBytes,
                afterAvailableBytes = afterRam.availableRamBytes,
                afterUsedPercent = afterRam.usedPercent,
                triggeredAtMillis = pending.triggeredAtMillis,
                completedAtMillis = System.currentTimeMillis()
            )
            prefsRepo.completeRestartReport(report)
            _uiState.update {
                it.copy(
                    ram = afterRam,
                    ramHistory = (it.ramHistory + afterRam.usedPercent).takeLast(20),
                    restartNoticeMessage = "Device reboot verified! Restart RAM Optimization Report is ready below."
                )
            }
        }
    }

    fun scanSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningSaf = true,
                    isFindingDuplicates = true,
                    isScanningPhotos = true,
                    safStatusMessage = null,
                    safFolderName = treeUri.lastPathSegment ?: "Selected Folder"
                )
            }
            val files = telemetryRepo.scanSafTree(treeUri)
            val duplicates = appInspector.findDuplicateGroups(files)
            val photos = appInspector.inspectPhotosFromSaf(files)
            _uiState.update {
                it.copy(
                    isScanningSaf = false,
                    isFindingDuplicates = false,
                    isScanningPhotos = false,
                    safScannedFiles = files,
                    duplicateGroups = duplicates,
                    photoEntries = photos,
                    safStatusMessage = if (files.isEmpty()) {
                        "No files found in the selected folder."
                    } else {
                        "Scanned ${files.size} files • ${files.count { f -> f.isLargeFile }} large • ${duplicates.size} duplicate group(s)."
                    }
                )
            }
        }
    }

    fun inspectPickedPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningPhotos = true) }
            val photos = appInspector.inspectPickedPhotos(uris)
            _uiState.update {
                it.copy(
                    isScanningPhotos = false,
                    photoEntries = photos
                )
            }
        }
    }

    fun toggleSafFile(uriString: String) {
        _uiState.update { state ->
            state.copy(
                safScannedFiles = state.safScannedFiles.map { file ->
                    if (file.uriString == uriString) file.copy(isSelected = !file.isSelected) else file
                }
            )
        }
    }

    fun deleteSelectedSafFiles() {
        viewModelScope.launch {
            val selectedUris = _uiState.value.safScannedFiles
                .filter { it.isSelected }
                .map { it.uriString }
            if (selectedUris.isEmpty()) return@launch
            deleteSpecificSafUris(selectedUris, "Folder / Large Files")
        }
    }

    fun deleteSpecificSafUris(uris: List<String>, label: String = "Duplicate / Photo Cleanup") {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningSaf = true) }
            val (count, freed) = telemetryRepo.deleteSafFiles(uris)
            if (freed > 0L) {
                prefsRepo.recordCleaningSession(
                    bytesFreed = freed,
                    itemsCount = count,
                    label = label
                )
            }
            val removedSet = if (count > 0) uris.toSet() else emptySet()
            val remainingFiles = _uiState.value.safScannedFiles.filterNot { it.uriString in removedSet }
            val remainingPhotos = _uiState.value.photoEntries.filterNot { it.uriString in removedSet }
            val remainingDups = appInspector.findDuplicateGroups(remainingFiles)
            val storage = telemetryRepo.getStorageSnapshot()
            val summary = telemetryRepo.computeHealthScore(storage, _uiState.value.ram, _uiState.value.battery)

            _uiState.update {
                it.copy(
                    isScanningSaf = false,
                    safScannedFiles = remainingFiles,
                    photoEntries = remainingPhotos,
                    duplicateGroups = remainingDups,
                    storage = storage,
                    scanSummary = summary,
                    safStatusMessage = "Removed $count file(s), freed ${formatBytes(freed)}."
                )
            }
        }
    }

    fun setProUnlocked(unlocked: Boolean) {
        viewModelScope.launch {
            prefsRepo.setProUnlocked(unlocked)
        }
    }

    fun switchAiMode(mode: AiMode) {
        if (_uiState.value.aiAssistantState is AiAssistantUiState.Loading ||
            _uiState.value.aiAssistantState is AiAssistantUiState.Streaming
        ) return

        hasUserChosenAiMode = true
        voiceController.stopListening()
        _uiState.update {
            it.copy(
                activeAiMode = mode,
                pendingAttachment = if (mode == AiMode.OFFLINE) null else it.pendingAttachment,
                aiAssistantState = AiAssistantUiState.Idle
            )
        }
    }

    fun setOnlineWebSearchEnabled(enabled: Boolean) {
        _uiState.update { it.copy(onlineWebSearchEnabled = enabled) }
    }

    fun toggleVoiceReplies() {
        val next = !_uiState.value.isVoiceRepliesEnabled
        if (!next) {
            voiceController.stopSpeaking()
        }
        _uiState.update { it.copy(isVoiceRepliesEnabled = next) }
    }

    fun startVoiceInput(preferBengali: Boolean = false) {
        val preferOffline = _uiState.value.activeAiMode == AiMode.OFFLINE || !_uiState.value.isNetworkConnected
        voiceController.startListening(
            preferOffline = preferOffline,
            preferBengali = preferBengali,
            onFinalResult = { transcript ->
                sendAssistantMessage(transcript)
            },
            onError = { errMsg ->
                _uiState.update { it.copy(aiAssistantState = AiAssistantUiState.Error(errMsg)) }
            }
        )
    }

    fun stopVoiceInput() {
        voiceController.stopListening()
    }

    fun attachImageUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AiMediaAttachmentHelper.loadImageAttachment(getApplication(), uri)
            }
            result.onSuccess { attachment ->
                _uiState.update {
                    it.copy(
                        pendingAttachment = attachment,
                        activeAiMode = AiMode.ONLINE,
                        aiAssistantState = AiAssistantUiState.Idle
                    )
                }
                hasUserChosenAiMode = true
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiAssistantState = AiAssistantUiState.Error(err.localizedMessage ?: "Failed to attach photo."))
                }
            }
        }
    }

    fun attachDocumentUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AiMediaAttachmentHelper.loadDocumentAttachment(getApplication(), uri)
            }
            result.onSuccess { attachment ->
                _uiState.update {
                    it.copy(
                        pendingAttachment = attachment,
                        activeAiMode = AiMode.ONLINE,
                        aiAssistantState = AiAssistantUiState.Idle
                    )
                }
                hasUserChosenAiMode = true
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiAssistantState = AiAssistantUiState.Error(err.localizedMessage ?: "Unsupported document."))
                }
            }
        }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(pendingAttachment = null) }
    }

    fun clearCurrentChat() {
        if (_uiState.value.aiAssistantState is AiAssistantUiState.Loading ||
            _uiState.value.aiAssistantState is AiAssistantUiState.Streaming
        ) return

        val mode = _uiState.value.activeAiMode
        voiceController.stopSpeaking()
        if (mode == AiMode.OFFLINE) {
            offlineAiEngine.resetContext()
            _uiState.update {
                it.copy(
                    offlineChatMessages = AiChatDefaults.offlineWelcome(),
                    aiAssistantState = AiAssistantUiState.Idle
                )
            }
            viewModelScope.launch { prefsRepo.clearChatHistory(isOnline = false) }
        } else {
            onlineChatHistory.clear()
            _uiState.update {
                it.copy(
                    onlineChatMessages = AiChatDefaults.onlineWelcome(),
                    pendingAttachment = null,
                    aiAssistantState = AiAssistantUiState.Idle
                )
            }
            viewModelScope.launch { prefsRepo.clearChatHistory(isOnline = true) }
        }
    }

    fun sendAssistantMessage(promptText: String) {
        val currentState = _uiState.value
        val attachment = if (currentState.activeAiMode == AiMode.ONLINE) currentState.pendingAttachment else null
        val trimmed = promptText.trim().ifBlank {
            when (attachment) {
                is AiAttachment.ImageAttachment -> "Analyze this image and describe everything useful."
                is AiAttachment.DocumentAttachment -> "Summarize this document clearly with key takeaways."
                null -> ""
            }
        }
        if (trimmed.isEmpty()) return
        if (currentState.aiAssistantState is AiAssistantUiState.Loading ||
            currentState.aiAssistantState is AiAssistantUiState.Streaming
        ) return

        val mode = currentState.activeAiMode

        // Verify live network before hitting Online AI
        if (mode == AiMode.ONLINE && !connectivityMonitor.isCurrentlyConnected()) {
            _uiState.update {
                it.copy(
                    isNetworkConnected = false,
                    aiAssistantState = AiAssistantUiState.Error(
                        "Internet connection is unavailable. Please connect to Wi-Fi/Mobile Data or switch to Offline AI Mode."
                    )
                )
            }
            return
        }

        val userMsgId = System.currentTimeMillis()
        val aiMsgId = userMsgId + 1L
        val attachmentLabel = attachment?.displayName

        _uiState.update { state ->
            val userMsg = ChatMessage(
                id = userMsgId,
                isUser = true,
                text = trimmed,
                mode = mode,
                attachmentLabel = attachmentLabel
            )
            val placeholderMsg = ChatMessage(
                id = aiMsgId,
                isUser = false,
                text = "",
                isStreaming = true,
                mode = mode
            )
            if (mode == AiMode.OFFLINE) {
                state.copy(
                    offlineChatMessages = state.offlineChatMessages + userMsg + placeholderMsg,
                    aiAssistantState = AiAssistantUiState.Loading
                )
            } else {
                state.copy(
                    onlineChatMessages = state.onlineChatMessages + userMsg + placeholderMsg,
                    pendingAttachment = null,
                    aiAssistantState = AiAssistantUiState.Loading
                )
            }
        }

        viewModelScope.launch {
            val snapshot = _uiState.value
            if (mode == AiMode.OFFLINE) {
                handleOfflineReply(aiMsgId, trimmed, snapshot)
            } else {
                handleOnlineReply(aiMsgId, trimmed, attachment, snapshot)
            }
        }
    }

    private suspend fun handleOfflineReply(
        aiMsgId: Long,
        userText: String,
        snapshot: DeviceUiState
    ) {
        delay(220L) // Brief thinking indicator beat
        val fullReply = withContext(Dispatchers.Default) {
            offlineAiEngine.generateReply(
                userInput = userText,
                storage = snapshot.storage,
                ram = snapshot.ram,
                battery = snapshot.battery,
                installedApps = snapshot.installedApps
            )
        }

        // Smooth local typing animation
        val words = fullReply.split(" ")
        val stepSize = if (words.size > 40) 4 else 2
        val built = StringBuilder()
        for (idx in words.indices step stepSize) {
            if (!viewModelScope.isActiveCompat()) break
            val end = (idx + stepSize).coerceAtMost(words.size)
            for (j in idx until end) {
                if (built.isNotEmpty()) built.append(' ')
                built.append(words[j])
            }
            val partial = built.toString()
            _uiState.update { state ->
                state.copy(
                    aiAssistantState = AiAssistantUiState.Streaming,
                    offlineChatMessages = state.offlineChatMessages.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = partial, isStreaming = true) else msg
                    }
                )
            }
            delay(28L)
        }

        _uiState.update { state ->
            state.copy(
                aiAssistantState = AiAssistantUiState.Idle,
                offlineChatMessages = state.offlineChatMessages.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fullReply, isStreaming = false) else msg
                }
            )
        }
        persistChat(isOnline = false, messages = _uiState.value.offlineChatMessages)
        if (_uiState.value.isVoiceRepliesEnabled) {
            voiceController.speak(fullReply)
        }
    }

    private suspend fun handleOnlineReply(
        aiMsgId: Long,
        userText: String,
        attachment: AiAttachment?,
        snapshot: DeviceUiState
    ) {
        val topCachedApps = snapshot.installedApps
            .sortedByDescending { it.cacheBytes }
            .take(5)
            .joinToString(", ") { "${it.appName} (${formatBytes(it.cacheBytes)})" }
            .ifBlank { "No cached apps scanned yet" }
        val weeklyCleaned = snapshot.weeklyBars.sumOf { it.bytesFreed }
        val weeklySummary = "7-day total cleaned: ${formatBytes(weeklyCleaned)}"

        val bitmap = (attachment as? AiAttachment.ImageAttachment)?.bitmap
        val docAttachment = attachment as? AiAttachment.DocumentAttachment

        try {
            val reply = aiRepo.streamAssistantReply(
                history = onlineChatHistory.toList(),
                userQuestion = userText,
                storage = snapshot.storage,
                ram = snapshot.ram,
                battery = snapshot.battery,
                installedAppsSummary = topCachedApps,
                weeklySummary = weeklySummary,
                useWebSearch = snapshot.onlineWebSearchEnabled,
                attachmentBitmap = bitmap,
                attachmentDocBytes = docAttachment?.pdfBytes,
                attachmentDocMimeType = docAttachment?.mimeType,
                attachmentDocText = docAttachment?.textContent,
                attachmentDisplayName = attachment?.displayName
            ) { partialText ->
                _uiState.update { state ->
                    state.copy(
                        aiAssistantState = AiAssistantUiState.Streaming,
                        onlineChatMessages = state.onlineChatMessages.map { msg ->
                            if (msg.id == aiMsgId) {
                                msg.copy(text = partialText, isStreaming = true)
                            } else {
                                msg
                            }
                        }
                    )
                }
            }

            if (reply.text.isNotBlank()) {
                val historyPrompt = if (attachment != null) {
                    "$userText [Attachment: ${attachment.displayName}]"
                } else {
                    userText
                }
                onlineChatHistory.add(content("user") { text(historyPrompt) })
                onlineChatHistory.add(content("model") { text(reply.text) })

                _uiState.update { state ->
                    state.copy(
                        aiAssistantState = AiAssistantUiState.Idle,
                        onlineChatMessages = state.onlineChatMessages.map { msg ->
                            if (msg.id == aiMsgId) {
                                msg.copy(
                                    text = reply.text,
                                    isStreaming = false,
                                    sources = reply.sources,
                                    searchSuggestionsHtml = reply.searchSuggestionsHtml
                                )
                            } else {
                                msg
                            }
                        }
                    )
                }
                persistChat(isOnline = true, messages = _uiState.value.onlineChatMessages)
                if (_uiState.value.isVoiceRepliesEnabled) {
                    voiceController.speak(reply.text)
                }
            } else {
                removeStreamingPlaceholderAndError(
                    aiMsgId = aiMsgId,
                    mode = AiMode.ONLINE,
                    errorMessage = "Online AI returned an empty response."
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Online AI timed out", e)
            removeStreamingPlaceholderAndError(
                aiMsgId = aiMsgId,
                mode = AiMode.ONLINE,
                errorMessage = "Request timed out. Check your internet connection or switch to Offline AI."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Online AI error", e)
            val errMsg = if (!connectivityMonitor.isCurrentlyConnected()) {
                "Internet connection lost. Switch to Offline AI Mode to continue chatting without internet."
            } else {
                e.localizedMessage ?: "Failed to contact Online AI service."
            }
            removeStreamingPlaceholderAndError(
                aiMsgId = aiMsgId,
                mode = AiMode.ONLINE,
                errorMessage = errMsg
            )
        }
    }

    private fun kotlinx.coroutines.CoroutineScope.isActiveCompat(): Boolean = isActive

    private suspend fun persistChat(isOnline: Boolean, messages: List<ChatMessage>) {
        val records = messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(35)
            .map { msg ->
                PersistedChatRecord(
                    id = msg.id,
                    isUser = msg.isUser,
                    text = msg.text,
                    attachmentLabel = msg.attachmentLabel
                )
            }
        prefsRepo.saveChatHistory(isOnline = isOnline, records = records)
    }

    private fun removeStreamingPlaceholderAndError(
        aiMsgId: Long,
        mode: AiMode,
        errorMessage: String
    ) {
        _uiState.update { state ->
            if (mode == AiMode.OFFLINE) {
                state.copy(
                    offlineChatMessages = state.offlineChatMessages
                        .filterNot { it.id == aiMsgId && it.text.isBlank() }
                        .map { if (it.id == aiMsgId) it.copy(isStreaming = false) else it },
                    aiAssistantState = AiAssistantUiState.Error(errorMessage)
                )
            } else {
                state.copy(
                    onlineChatMessages = state.onlineChatMessages
                        .filterNot { it.id == aiMsgId && it.text.isBlank() }
                        .map { if (it.id == aiMsgId) it.copy(isStreaming = false) else it },
                    aiAssistantState = AiAssistantUiState.Error(errorMessage)
                )
            }
        }
    }

    fun generateStorageHealthAudit() {
        if (_uiState.value.storageAuditState is StorageAuditUiState.Loading) return

        viewModelScope.launch {
            _uiState.update { it.copy(storageAuditState = StorageAuditUiState.Loading) }
            val stateSnapshot = _uiState.value
            try {
                val report = aiRepo.generateStorageHealthAudit(
                    storage = stateSnapshot.storage,
                    ram = stateSnapshot.ram,
                    battery = stateSnapshot.battery
                )
                _uiState.update { it.copy(storageAuditState = StorageAuditUiState.Success(report)) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Storage audit timed out", e)
                _uiState.update {
                    it.copy(
                        storageAuditState = StorageAuditUiState.Error(
                            "Storage health audit timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Storage audit failed", e)
                _uiState.update {
                    it.copy(
                        storageAuditState = StorageAuditUiState.Error(
                            e.localizedMessage ?: "Failed to generate storage health report."
                        )
                    )
                }
            }
        }
    }
}
