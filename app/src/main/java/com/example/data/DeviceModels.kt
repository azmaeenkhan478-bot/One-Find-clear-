package com.example.data

import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class CacheCategoryType {
    INTERNAL_CACHE,
    EXTERNAL_CACHE,
    CODE_CACHE,
    RESIDUAL_TEMP
}

data class CacheCategoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val fileCount: Int,
    val categoryType: CacheCategoryType,
    val isSelected: Boolean = true
)

data class StorageSnapshot(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val usedPercent: Float = 0f,
    val appCacheBytes: Long = 0L,
    val externalCacheBytes: Long = 0L,
    val codeCacheBytes: Long = 0L,
    val tempFilesBytes: Long = 0L,
    val allocatableBytes: Long = 0L,
    val isLowStorage: Boolean = false,
    val sdCardMounted: Boolean = false,
    val sdCardLabel: String = "No SD Card Detected",
    val sdTotalBytes: Long = 0L,
    val sdFreeBytes: Long = 0L,
    val sdUsedBytes: Long = 0L
) {
    val totalReclaimableAppBytes: Long
        get() = appCacheBytes + externalCacheBytes + codeCacheBytes + tempFilesBytes

    val pressureLabel: String
        get() = when {
            usedPercent >= 90f -> "Critical"
            usedPercent >= 75f -> "High"
            usedPercent >= 55f -> "Moderate"
            else -> "Optimal"
        }
}

data class RamSnapshot(
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val usedRamBytes: Long = 0L,
    val usedPercent: Float = 0f,
    val isLowMemory: Boolean = false,
    val lowMemoryThresholdBytes: Long = 0L,
    val appHeapUsedBytes: Long = 0L,
    val appHeapMaxBytes: Long = 0L
) {
    val pressureLabel: String
        get() = when {
            isLowMemory || usedPercent >= 88f -> "High Pressure"
            usedPercent >= 70f -> "Moderate Load"
            else -> "Smooth"
        }
}

data class BatterySnapshot(
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val chargeSource: String = "Battery",
    val temperatureCelsius: Float = 0f,
    val voltageMv: Int = 0,
    val healthLabel: String = "Good",
    val technology: String = "Li-ion",
    val currentNowMa: Int? = null,
    val statusLabel: String = "Discharging"
) {
    val temperatureFahrenheit: Float
        get() = (temperatureCelsius * 9f / 5f) + 32f

    val thermalStatus: String
        get() = when {
            temperatureCelsius >= 43f -> "Overheating"
            temperatureCelsius >= 38f -> "Warm"
            temperatureCelsius <= 5f -> "Cold"
            else -> "Normal"
        }
}

data class InstalledAppEntry(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val apkSizeBytes: Long,
    val cacheBytes: Long,
    val dataBytes: Long,
    val isCacheKnown: Boolean,
    val appGroup: String,
    val grantedSensitivePermissions: List<String>,
    val lastUpdatedMillis: Long,
    val isSelected: Boolean = false
) {
    val isLargeCache: Boolean
        get() = cacheBytes >= 10L * 1024L * 1024L

    val isLargeApp: Boolean
        get() = apkSizeBytes >= 50L * 1024L * 1024L
}

data class DefaultHandlerEntry(
    val roleName: String,
    val packageName: String,
    val appLabel: String,
    val isSystemChooser: Boolean
)

data class DuplicateGroup(
    val sha256: String,
    val fileSizeBytes: Long,
    val files: List<SafScannedFile>
) {
    val wastedBytes: Long
        get() = if (files.size > 1) fileSizeBytes * (files.size - 1) else 0L
}

data class SafScannedFile(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val lastModifiedMillis: Long,
    val isSelected: Boolean = false
) {
    val isLargeFile: Boolean
        get() = sizeBytes >= 5L * 1024L * 1024L
}

data class PhotoEntry(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val isLargePhoto: Boolean
)

data class CleaningHistoryRecord(
    val timestampMillis: Long,
    val bytesFreed: Long,
    val itemsCount: Int,
    val label: String
)

data class DailyCleaningBar(
    val dayLabel: String,
    val bytesFreed: Long
)

enum class ScanPhase {
    IDLE,
    SCANNING_CACHE,
    SCANNING_RAM,
    SCANNING_BATTERY,
    SCANNING_STORAGE,
    COMPLETED
}

data class ScanFinding(
    val title: String,
    val detail: String,
    val severity: FindingSeverity
)

enum class FindingSeverity {
    GOOD,
    INFO,
    WARNING
}

data class ScanSummary(
    val healthScore: Int = 88,
    val reclaimableBytes: Long = 0L,
    val ramUsedPercent: Float = 0f,
    val batteryTempC: Float = 0f,
    val batteryLevel: Int = 0,
    val findings: List<ScanFinding> = emptyList(),
    val lastScanTimeMillis: Long = 0L
)

data class BackgroundProcessEntry(
    val packageName: String,
    val appName: String,
    val lastActiveMillis: Long,
    val memoryBytes: Long,
    val isMemoryMeasured: Boolean,
    val isSystemEssential: Boolean,
    val statusLabel: String
)

data class PendingRestartAudit(
    val beforeUsedBytes: Long,
    val beforeAvailableBytes: Long,
    val beforeTotalBytes: Long,
    val beforeUsedPercent: Float,
    val bootUptimeAtTriggerMs: Long,
    val triggeredAtMillis: Long
)

data class RestartOptimizationReport(
    val beforeUsedBytes: Long,
    val beforeAvailableBytes: Long,
    val beforeTotalBytes: Long,
    val beforeUsedPercent: Float,
    val afterUsedBytes: Long,
    val afterAvailableBytes: Long,
    val afterUsedPercent: Float,
    val triggeredAtMillis: Long,
    val completedAtMillis: Long
)

data class OptimizationResult(
    val bytesFreed: Long,
    val heapDeltaBytes: Long,
    val message: String,
    val beforeUsedBytes: Long = 0L,
    val beforeAvailableBytes: Long = 0L,
    val beforeUsedPercent: Float = 0f,
    val afterUsedBytes: Long = 0L,
    val afterAvailableBytes: Long = 0L,
    val afterUsedPercent: Float = 0f,
    val closedProcessesCount: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
        .coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups >= 2) {
        String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    } else {
        String.format(Locale.US, "%.0f %s", value, units[digitGroups])
    }
}
