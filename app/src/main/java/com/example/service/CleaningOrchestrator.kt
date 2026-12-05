package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CleaningMode {
    AUTOMATIC,
    MANUAL
}

enum class CleaningPromptPreference {
    ASK_EVERY_TIME,
    DONT_ASK_AGAIN
}

enum class CleanedAppStatus {
    CLEANED,
    ALREADY_EMPTY,
    SKIPPED,
    MANUAL_DONE
}

data class CleanedAppReportItem(
    val packageName: String,
    val appName: String,
    val cacheBeforeBytes: Long,
    val freedBytes: Long,
    val status: CleanedAppStatus
)

data class CleaningSessionState(
    val isActive: Boolean = false,
    val mode: CleaningMode = CleaningMode.AUTOMATIC,
    val turboMode: Boolean = false,
    val queuePackages: List<String> = emptyList(),
    val queueAppNames: List<String> = emptyList(),
    val queueCacheBytes: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val currentStepLabel: String = "",
    val completedCount: Int = 0,
    val cleanedBytesTotal: Long = 0L,
    val reportItems: List<CleanedAppReportItem> = emptyList(),
    val startedAtMillis: Long = 0L,
    val finishedAtMillis: Long = 0L,
    val isFinished: Boolean = false,
    val wasCancelled: Boolean = false
) {
    val totalCount: Int get() = queuePackages.size
    val totalInitialCacheBytes: Long get() = queueCacheBytes.sum()
    val currentPackage: String? get() = queuePackages.getOrNull(currentIndex)
    val currentAppName: String get() = queueAppNames.getOrNull(currentIndex) ?: ""
    val currentCacheBytes: Long get() = queueCacheBytes.getOrElse(currentIndex) { 0L }
    val currentStepDisplayNumber: Int
        get() = if (totalCount == 0) 0 else (currentIndex + 1).coerceAtMost(totalCount)
    val progressFraction: Float
        get() = if (totalCount == 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    val progressPercent: Int get() = (progressFraction * 100).toInt()
    val durationSeconds: Long
        get() = if (finishedAtMillis > startedAtMillis) {
            ((finishedAtMillis - startedAtMillis) / 1000L).coerceAtLeast(1L)
        } else {
            0L
        }
}

object CleaningOrchestrator {
    private val _session = MutableStateFlow(CleaningSessionState())
    val session: StateFlow<CleaningSessionState> = _session.asStateFlow()

    @Volatile
    var isServiceConnected: Boolean = false

    @Volatile
    var lastAutoStepTimestamp: Long = 0L

    fun startSession(
        packages: List<String>,
        appNames: List<String>,
        cacheBytesList: List<Long>,
        mode: CleaningMode,
        turboMode: Boolean
    ) {
        if (packages.isEmpty()) return
        val normalizedSizes = packages.indices.map { idx ->
            cacheBytesList.getOrElse(idx) { 0L }.coerceAtLeast(0L)
        }
        _session.value = CleaningSessionState(
            isActive = true,
            mode = mode,
            turboMode = turboMode,
            queuePackages = packages,
            queueAppNames = appNames,
            queueCacheBytes = normalizedSizes,
            currentIndex = 0,
            currentStepLabel = if (mode == CleaningMode.AUTOMATIC) {
                "Opening App Info for ${appNames.firstOrNull().orEmpty()}..."
            } else {
                "Tap Storage & cache -> Clear cache, then return"
            },
            completedCount = 0,
            cleanedBytesTotal = 0L,
            reportItems = emptyList(),
            startedAtMillis = System.currentTimeMillis(),
            finishedAtMillis = 0L,
            isFinished = false,
            wasCancelled = false
        )
    }

    fun updateStepLabel(label: String) {
        _session.update { it.copy(currentStepLabel = label) }
    }

    fun advanceToNext(
        status: CleanedAppStatus = CleanedAppStatus.CLEANED,
        freedBytesOverride: Long? = null
    ): Boolean {
        var hasMore = false
        _session.update { state ->
            if (!state.isActive) return@update state
            val pkg = state.currentPackage ?: return@update state
            val appName = state.currentAppName
            val beforeBytes = state.currentCacheBytes

            val freedForApp = when (status) {
                CleanedAppStatus.CLEANED, CleanedAppStatus.MANUAL_DONE ->
                    (freedBytesOverride ?: beforeBytes).coerceAtLeast(0L)
                CleanedAppStatus.ALREADY_EMPTY, CleanedAppStatus.SKIPPED -> 0L
            }

            val updatedReport = state.reportItems + CleanedAppReportItem(
                packageName = pkg,
                appName = appName,
                cacheBeforeBytes = beforeBytes,
                freedBytes = freedForApp,
                status = status
            )
            val updatedTotalFreed = state.cleanedBytesTotal + freedForApp
            val nextIdx = state.currentIndex + 1
            val newCompleted = (state.completedCount + 1).coerceAtMost(state.totalCount)

            if (nextIdx >= state.totalCount) {
                hasMore = false
                state.copy(
                    isActive = false,
                    completedCount = state.totalCount,
                    cleanedBytesTotal = updatedTotalFreed,
                    reportItems = updatedReport,
                    finishedAtMillis = System.currentTimeMillis(),
                    currentStepLabel = "All ${state.totalCount} app(s) processed",
                    isFinished = true
                )
            } else {
                hasMore = true
                state.copy(
                    currentIndex = nextIdx,
                    completedCount = newCompleted,
                    cleanedBytesTotal = updatedTotalFreed,
                    reportItems = updatedReport,
                    currentStepLabel = if (state.mode == CleaningMode.AUTOMATIC) {
                        "Opening ${state.queueAppNames.getOrNull(nextIdx).orEmpty()}..."
                    } else {
                        "Tap Clear cache in App Info, then return"
                    }
                )
            }
        }
        return hasMore
    }

    fun cancelSession() {
        _session.update {
            if (!it.isActive) return@update it
            it.copy(
                isActive = false,
                wasCancelled = true,
                finishedAtMillis = System.currentTimeMillis(),
                currentStepLabel = "Stopped by user"
            )
        }
    }

    fun resetSession() {
        _session.value = CleaningSessionState()
    }
}
