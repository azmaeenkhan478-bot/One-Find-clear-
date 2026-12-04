package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiOptimizerRepository
import com.example.ai.StorageHealthAuditReport
import com.example.data.AppAndFileInspector
import com.example.data.BatterySnapshot
import com.example.data.CacheCategoryItem
import com.example.data.DailyCleaningBar
import com.example.data.DefaultHandlerEntry
import com.example.data.DeviceTelemetryRepository
import com.example.data.DuplicateGroup
import com.example.data.InstalledAppEntry
import com.example.data.OptimizationResult
import com.example.data.PhotoEntry
import com.example.data.PreferencesRepository
import com.example.data.RamSnapshot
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AiAssistantUiState {
    data object Idle : AiAssistantUiState
    data object Loading : AiAssistantUiState
    data object Streaming : AiAssistantUiState
    data class Error(val message: String) : AiAssistantUiState
}

sealed interface StorageAuditUiState {
    data object Idle : StorageAuditUiState
    data object Loading : StorageAuditUiState
    data class Success(val report: StorageHealthAuditReport) : StorageAuditUiState
    data class Error(val message: String) : StorageAuditUiState
}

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
    val chatMessages: List<ChatMessage> = listOf(
        ChatMessage(
            id = 1L,
            isUser = false,
            text = "Hello! I'm your One Find Clear AI Smart Assistant. Ask me anything about freeing storage, clearing app caches, boosting RAM, or battery health—I read your live device telemetry automatically."
        )
    ),
    val aiAssistantState: AiAssistantUiState = AiAssistantUiState.Idle,
    val storageAuditState: StorageAuditUiState = StorageAuditUiState.Idle
) {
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
    private val aiRepo = AiOptimizerRepository()
    private val chatHistory = mutableListOf<Content>()
    private var pendingAutoCleanAfterAccessibility = false

    private val _uiState = MutableStateFlow(DeviceUiState())
    val uiState: StateFlow<DeviceUiState> = _uiState.asStateFlow()

    init {
        refreshAllMetrics()
        refreshInstalledApps()
        refreshDefaultHandlers()
        observeBatteryUpdates()
        observePreferences()
        observeCleaningSession()
        startRamMonitorLoop()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                val bars = prefsRepo.buildWeeklyBars(prefs.cleaningHistory)
                _uiState.update { it.copy(preferences = prefs, weeklyBars = bars) }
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

    fun optimizeRam() {
        viewModelScope.launch {
            _uiState.update { it.copy(isOptimizingRam = true) }
            delay(450)
            val result = telemetryRepo.optimizeMemory()
            if (result.bytesFreed > 0L) {
                prefsRepo.recordCleaningSession(
                    bytesFreed = result.bytesFreed,
                    itemsCount = 1,
                    label = "RAM Optimization"
                )
            }
            val ram = telemetryRepo.getRamSnapshot()
            val storage = telemetryRepo.getStorageSnapshot()
            val summary = telemetryRepo.computeHealthScore(storage, ram, _uiState.value.battery)

            _uiState.update {
                it.copy(
                    isOptimizingRam = false,
                    ram = ram,
                    ramHistory = (it.ramHistory + ram.usedPercent).takeLast(20),
                    storage = storage,
                    scanSummary = summary,
                    lastRamOptimization = result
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

    fun sendAssistantMessage(promptText: String) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty()) return
        if (_uiState.value.aiAssistantState is AiAssistantUiState.Loading ||
            _uiState.value.aiAssistantState is AiAssistantUiState.Streaming
        ) return

        val userMsgId = System.currentTimeMillis()
        val aiMsgId = userMsgId + 1L

        _uiState.update { state ->
            state.copy(
                chatMessages = state.chatMessages +
                    ChatMessage(id = userMsgId, isUser = true, text = trimmed) +
                    ChatMessage(id = aiMsgId, isUser = false, text = "", isStreaming = true),
                aiAssistantState = AiAssistantUiState.Loading
            )
        }

        viewModelScope.launch {
            val snapshot = _uiState.value
            try {
                val reply = aiRepo.streamAssistantReply(
                    history = chatHistory.toList(),
                    userQuestion = trimmed,
                    storage = snapshot.storage,
                    ram = snapshot.ram,
                    battery = snapshot.battery
                ) { partialText ->
                    _uiState.update { state ->
                        state.copy(
                            aiAssistantState = AiAssistantUiState.Streaming,
                            chatMessages = state.chatMessages.map { msg ->
                                if (msg.id == aiMsgId) {
                                    msg.copy(text = partialText, isStreaming = true)
                                } else {
                                    msg
                                }
                            }
                        )
                    }
                }

                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _uiState.update { state ->
                        state.copy(
                            aiAssistantState = AiAssistantUiState.Idle,
                            chatMessages = state.chatMessages.map { msg ->
                                if (msg.id == aiMsgId) {
                                    msg.copy(text = reply, isStreaming = false)
                                } else {
                                    msg
                                }
                            }
                        )
                    }
                } else {
                    removeStreamingPlaceholderAndError(aiMsgId, "AI assistant returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Assistant timed out", e)
                removeStreamingPlaceholderAndError(aiMsgId, "Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Assistant error", e)
                removeStreamingPlaceholderAndError(
                    aiMsgId,
                    e.localizedMessage ?: "Failed to contact AI Smart Assistant."
                )
            }
        }
    }

    private fun removeStreamingPlaceholderAndError(aiMsgId: Long, errorMessage: String) {
        _uiState.update { state ->
            state.copy(
                chatMessages = state.chatMessages.filterNot { it.id == aiMsgId && it.text.isBlank() }
                    .map { if (it.id == aiMsgId) it.copy(isStreaming = false) else it },
                aiAssistantState = AiAssistantUiState.Error(errorMessage)
            )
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
