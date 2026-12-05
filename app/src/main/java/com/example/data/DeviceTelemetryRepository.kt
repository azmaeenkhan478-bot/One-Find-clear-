package com.example.data

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

class DeviceTelemetryRepository(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val storageManager =
        context.getSystemService(Context.STORAGE_SERVICE) as StorageManager

    suspend fun getStorageSnapshot(): StorageSnapshot = withContext(Dispatchers.IO) {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        val totalBytes = statFs.totalBytes
        val freeBytes = statFs.availableBytes
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
        val usedPercent = if (totalBytes > 0L) {
            (usedBytes.toFloat() / totalBytes.toFloat()) * 100f
        } else {
            0f
        }

        val internalCache = dirSizeAndCount(context.cacheDir).first
        val externalCache = context.externalCacheDir?.let { dirSizeAndCount(it).first } ?: 0L
        val codeCache = dirSizeAndCount(context.codeCacheDir).first
        val tempDir = File(context.filesDir, "temp_diagnostics")
        val tempBytes = if (tempDir.exists()) dirSizeAndCount(tempDir).first else 0L

        val allocatable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                storageManager.getAllocatableBytes(StorageManager.UUID_DEFAULT)
            }.getOrDefault(0L)
        } else {
            0L
        }

        var sdMounted = false
        var sdLabel = "No Removable SD Card"
        var sdTotal = 0L
        var sdFree = 0L
        var sdUsed = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val removableVolume = storageManager.storageVolumes.firstOrNull { vol ->
                vol.isRemovable && vol.directory != null
            }
            if (removableVolume != null && removableVolume.directory != null) {
                runCatching {
                    val sdStat = StatFs(removableVolume.directory!!.path)
                    sdMounted = true
                    sdLabel = removableVolume.getDescription(context) ?: "SD Card"
                    sdTotal = sdStat.totalBytes
                    sdFree = sdStat.availableBytes
                    sdUsed = (sdTotal - sdFree).coerceAtLeast(0L)
                }
            }
        } else {
            val extDirs = context.getExternalFilesDirs(null)
            if (extDirs.size > 1 && extDirs[1] != null) {
                runCatching {
                    val sdStat = StatFs(extDirs[1].path)
                    sdMounted = true
                    sdLabel = "Removable SD Storage"
                    sdTotal = sdStat.totalBytes
                    sdFree = sdStat.availableBytes
                    sdUsed = (sdTotal - sdFree).coerceAtLeast(0L)
                }
            }
        }

        StorageSnapshot(
            totalBytes = totalBytes,
            freeBytes = freeBytes,
            usedBytes = usedBytes,
            usedPercent = usedPercent,
            appCacheBytes = internalCache,
            externalCacheBytes = externalCache,
            codeCacheBytes = codeCache,
            tempFilesBytes = tempBytes,
            allocatableBytes = allocatable,
            isLowStorage = usedPercent >= 88f,
            sdCardMounted = sdMounted,
            sdCardLabel = sdLabel,
            sdTotalBytes = sdTotal,
            sdFreeBytes = sdFree,
            sdUsedBytes = sdUsed
        )
    }

    suspend fun getCacheCategories(): List<CacheCategoryItem> = withContext(Dispatchers.IO) {
        val (internalBytes, internalCount) = dirSizeAndCount(context.cacheDir)
        val (externalBytes, externalCount) = context.externalCacheDir?.let {
            dirSizeAndCount(it)
        } ?: (0L to 0)
        val (codeBytes, codeCount) = dirSizeAndCount(context.codeCacheDir)
        val tempDir = File(context.filesDir, "temp_diagnostics")
        val (tempBytes, tempCount) = if (tempDir.exists()) dirSizeAndCount(tempDir) else (0L to 0)

        listOf(
            CacheCategoryItem(
                id = "internal_cache",
                title = "App Internal Cache",
                subtitle = "Temporary HTTP, thumbnail & UI buffers",
                bytes = internalBytes,
                fileCount = internalCount,
                categoryType = CacheCategoryType.INTERNAL_CACHE
            ),
            CacheCategoryItem(
                id = "external_cache",
                title = "External Media Cache",
                subtitle = "Shared storage cache files",
                bytes = externalBytes,
                fileCount = externalCount,
                categoryType = CacheCategoryType.EXTERNAL_CACHE
            ),
            CacheCategoryItem(
                id = "code_cache",
                title = "Compiled Code Cache",
                subtitle = "JIT & shader compilation cache",
                bytes = codeBytes,
                fileCount = codeCount,
                categoryType = CacheCategoryType.CODE_CACHE
            ),
            CacheCategoryItem(
                id = "residual_temp",
                title = "Diagnostic Temp Logs",
                subtitle = "Old scan & session scratch logs",
                bytes = tempBytes,
                fileCount = tempCount,
                categoryType = CacheCategoryType.RESIDUAL_TEMP
            )
        )
    }

    suspend fun cleanCacheCategories(selectedTypes: Set<CacheCategoryType>): Long =
        withContext(Dispatchers.IO) {
            var freed = 0L
            if (CacheCategoryType.INTERNAL_CACHE in selectedTypes) {
                freed += deleteChildren(context.cacheDir)
            }
            if (CacheCategoryType.EXTERNAL_CACHE in selectedTypes) {
                context.externalCacheDir?.let { freed += deleteChildren(it) }
            }
            if (CacheCategoryType.CODE_CACHE in selectedTypes) {
                freed += deleteChildren(context.codeCacheDir)
            }
            if (CacheCategoryType.RESIDUAL_TEMP in selectedTypes) {
                val tempDir = File(context.filesDir, "temp_diagnostics")
                if (tempDir.exists()) {
                    freed += deleteChildren(tempDir)
                }
            }
            freed
        }

    fun getRamSnapshot(): RamSnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceIn(0L, total)
        val used = (total - avail).coerceAtLeast(0L)
        val usedPercent = (used.toFloat() / total.toFloat()) * 100f

        val runtime = Runtime.getRuntime()
        val heapUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val heapMax = runtime.maxMemory().coerceAtLeast(1L)

        return RamSnapshot(
            totalRamBytes = total,
            availableRamBytes = avail,
            usedRamBytes = used,
            usedPercent = usedPercent,
            isLowMemory = memInfo.lowMemory,
            lowMemoryThresholdBytes = memInfo.threshold,
            appHeapUsedBytes = heapUsed,
            appHeapMaxBytes = heapMax
        )
    }

    suspend fun loadRunningBackgroundApps(hasUsageAccess: Boolean): List<BackgroundProcessEntry> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val resultMap = linkedMapOf<String, BackgroundProcessEntry>()

            // 1. Inspect accessible running processes reported by ActivityManager
            val runningProcs = runCatching { activityManager.runningAppProcesses }.getOrNull().orEmpty()
            for (proc in runningProcs) {
                val pkgList = proc.pkgList ?: arrayOf(proc.processName.substringBefore(':'))
                val memBytes = runCatching {
                    val info = activityManager.getProcessMemoryInfo(intArrayOf(proc.pid))
                    (info.firstOrNull()?.totalPss ?: 0) * 1024L
                }.getOrDefault(0L)

                for (pkg in pkgList) {
                    if (pkg.isBlank() || pkg == context.packageName) continue
                    val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (isSystem) continue
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    val existing = resultMap[pkg]
                    val combinedMem = maxOf(existing?.memoryBytes ?: 0L, memBytes)
                    resultMap[pkg] = BackgroundProcessEntry(
                        packageName = pkg,
                        appName = label,
                        lastActiveMillis = System.currentTimeMillis(),
                        memoryBytes = combinedMem,
                        isMemoryMeasured = combinedMem > 0L,
                        isSystemEssential = false,
                        statusLabel = if (proc.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE) {
                            "Active Service"
                        } else {
                            "Background Cached"
                        }
                    )
                }
            }

            // 2. When Usage Access is granted, include recently active user apps eligible for background stop
            if (hasUsageAccess) {
                val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                val endTime = System.currentTimeMillis()
                val startTime = endTime - 4L * 60L * 60L * 1000L
                val stats = runCatching {
                    usageManager?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
                }.getOrNull().orEmpty()

                for (stat in stats.sortedByDescending { it.lastTimeUsed }) {
                    val pkg = stat.packageName ?: continue
                    if (pkg == context.packageName || stat.lastTimeUsed <= 0L) continue
                    if (pkg in resultMap) continue
                    val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (isSystem) continue
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    resultMap[pkg] = BackgroundProcessEntry(
                        packageName = pkg,
                        appName = label,
                        lastActiveMillis = stat.lastTimeUsed,
                        memoryBytes = 0L,
                        isMemoryMeasured = false,
                        isSystemEssential = false,
                        statusLabel = "Recent Background App"
                    )
                    if (resultMap.size >= 24) break
                }
            }

            resultMap.values.sortedWith(
                compareByDescending<BackgroundProcessEntry> { it.memoryBytes }
                    .thenByDescending { it.lastActiveMillis }
            )
        }

    suspend fun killBackgroundProcess(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (packageName.isBlank() || packageName == context.packageName) return@withContext false
        val appInfo = runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.getOrNull()
            ?: return@withContext false
        // Never force-stop or interfere with essential system processes
        if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
            return@withContext false
        }
        runCatching {
            activityManager.killBackgroundProcesses(packageName)
            true
        }.getOrDefault(false)
    }

    suspend fun optimizeMemory(eligiblePackages: List<String> = emptyList()): OptimizationResult =
        withContext(Dispatchers.Default) {
            val beforeRam = getRamSnapshot()
            var closedCount = 0
            for (pkg in eligiblePackages) {
                if (killBackgroundProcess(pkg)) {
                    closedCount++
                }
            }
            val cacheFreed = cleanCacheCategories(
                setOf(CacheCategoryType.INTERNAL_CACHE, CacheCategoryType.RESIDUAL_TEMP)
            )
            System.gc()
            System.runFinalization()
            val afterRam = getRamSnapshot()
            val heapFreed = (beforeRam.appHeapUsedBytes - afterRam.appHeapUsedBytes).coerceAtLeast(0L)
            val systemDelta = (afterRam.availableRamBytes - beforeRam.availableRamBytes).coerceAtLeast(0L)
            val totalFreed = maxOf(cacheFreed + heapFreed, systemDelta)
            val summaryMsg = buildString {
                if (closedCount > 0) {
                    append("Requested stop on $closedCount eligible background app(s) and trimmed heap")
                } else {
                    append("Runtime heap compacted and local app temp cache trimmed")
                }
                if (totalFreed > 0L) {
                    append(" (${formatBytes(totalFreed)} delta).")
                } else {
                    append(". Android manages active system RAM automatically.")
                }
            }
            OptimizationResult(
                bytesFreed = totalFreed,
                heapDeltaBytes = heapFreed,
                message = summaryMsg,
                beforeUsedBytes = beforeRam.usedRamBytes,
                beforeAvailableBytes = beforeRam.availableRamBytes,
                beforeUsedPercent = beforeRam.usedPercent,
                afterUsedBytes = afterRam.usedRamBytes,
                afterAvailableBytes = afterRam.availableRamBytes,
                afterUsedPercent = afterRam.usedPercent,
                closedProcessesCount = closedCount
            )
        }

    fun getCurrentBatterySnapshot(): BatterySnapshot {
        val stickyIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        return parseBatteryIntent(stickyIntent)
    }

    fun observeBattery(): Flow<BatterySnapshot> = callbackFlow {
        trySend(getCurrentBatterySnapshot())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(parseBatteryIntent(intent))
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun parseBatteryIntent(intent: Intent?): BatterySnapshot {
        if (intent == null) {
            val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                .takeIf { it in 0..100 } ?: 0
            return BatterySnapshot(levelPercent = level)
        }

        val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val levelPercent = if (rawLevel >= 0) {
            ((rawLevel * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                .takeIf { it in 0..100 } ?: 0
        }

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Discharging"
        }

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val chargeSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 280)
        val tempCelsius = tempTenths / 10f
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)

        val healthCode = intent.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_GOOD
        )
        val healthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Fair"
        }

        val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.ifBlank { "Li-ion" }
            ?: "Li-ion"

        val currentMicro = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (currentMicro != Int.MIN_VALUE && currentMicro != 0) {
            currentMicro / 1000
        } else {
            null
        }

        return BatterySnapshot(
            levelPercent = levelPercent,
            isCharging = isCharging,
            chargeSource = chargeSource,
            temperatureCelsius = tempCelsius,
            voltageMv = voltageMv,
            healthLabel = healthLabel,
            technology = tech,
            currentNowMa = currentMa,
            statusLabel = statusLabel
        )
    }

    suspend fun scanSafTree(treeUri: Uri): List<SafScannedFile> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SafScannedFile>()
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<String>()
        queue.add(rootDocId)

        var visitedDirs = 0
        while (queue.isNotEmpty() && visitedDirs < 60 && results.size < 250) {
            val currentDocId = queue.removeFirst()
            visitedDirs++
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && results.size < 250) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: "Unnamed"
                        val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                        val size = if (!cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val mod = if (!cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(docId)
                        } else {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            results.add(
                                SafScannedFile(
                                    uriString = fileUri.toString(),
                                    name = name,
                                    sizeBytes = size,
                                    mimeType = mime,
                                    lastModifiedMillis = mod,
                                    isSelected = size >= 10L * 1024L * 1024L ||
                                        name.endsWith(".tmp", ignoreCase = true) ||
                                        name.endsWith(".log", ignoreCase = true)
                                )
                            )
                        }
                    }
                }
            }
        }
        results.sortedByDescending { it.sizeBytes }
    }

    suspend fun deleteSafFiles(uris: List<String>): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var deletedCount = 0
        var freedBytes = 0L
        val resolver = context.contentResolver
        for (uriStr in uris) {
            runCatching {
                val uri = Uri.parse(uriStr)
                var fileSize = 0L
                resolver.query(
                    uri,
                    arrayOf(DocumentsContract.Document.COLUMN_SIZE),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) {
                        fileSize = c.getLong(0)
                    }
                }
                if (DocumentsContract.deleteDocument(resolver, uri)) {
                    deletedCount++
                    freedBytes += fileSize
                }
            }
        }
        deletedCount to freedBytes
    }

    fun computeHealthScore(
        storage: StorageSnapshot,
        ram: RamSnapshot,
        battery: BatterySnapshot
    ): ScanSummary {
        var score = 100
        val findings = mutableListOf<ScanFinding>()

        when {
            storage.usedPercent >= 90f -> {
                score -= 28
                findings += ScanFinding(
                    "Critical Storage Pressure",
                    "${storage.usedPercent.toInt()}% of internal storage is full. Free space to avoid slowdowns.",
                    FindingSeverity.WARNING
                )
            }
            storage.usedPercent >= 75f -> {
                score -= 14
                findings += ScanFinding(
                    "Storage Getting Tight",
                    "${formatBytes(storage.freeBytes)} remaining (${storage.usedPercent.toInt()}% used).",
                    FindingSeverity.INFO
                )
            }
            else -> {
                findings += ScanFinding(
                    "Healthy Storage Headroom",
                    "${formatBytes(storage.freeBytes)} free out of ${formatBytes(storage.totalBytes)}.",
                    FindingSeverity.GOOD
                )
            }
        }

        if (storage.totalReclaimableAppBytes >= 512L * 1024L) {
            score -= 6
            findings += ScanFinding(
                "App Cache Ready to Clear",
                "${formatBytes(storage.totalReclaimableAppBytes)} in local app & code caches.",
                FindingSeverity.INFO
            )
        }

        when {
            ram.isLowMemory || ram.usedPercent >= 88f -> {
                score -= 20
                findings += ScanFinding(
                    "High RAM Pressure",
                    "${ram.usedPercent.toInt()}% memory active. Close heavy background apps or trim heap.",
                    FindingSeverity.WARNING
                )
            }
            ram.usedPercent >= 72f -> {
                score -= 8
                findings += ScanFinding(
                    "Moderate RAM Usage",
                    "${formatBytes(ram.availableRamBytes)} RAM currently available.",
                    FindingSeverity.INFO
                )
            }
            else -> {
                findings += ScanFinding(
                    "Smooth Memory Headroom",
                    "${formatBytes(ram.availableRamBytes)} free of ${formatBytes(ram.totalRamBytes)} RAM.",
                    FindingSeverity.GOOD
                )
            }
        }

        when {
            battery.temperatureCelsius >= 42f -> {
                score -= 18
                findings += ScanFinding(
                    "Battery Running Hot (${battery.temperatureCelsius}°C)",
                    "Pause heavy tasks or fast charging to protect cell longevity.",
                    FindingSeverity.WARNING
                )
            }
            battery.levelPercent in 1..15 && !battery.isCharging -> {
                score -= 10
                findings += ScanFinding(
                    "Low Battery (${battery.levelPercent}%)",
                    "Enable Battery Saver to extend remaining runtime.",
                    FindingSeverity.WARNING
                )
            }
            else -> {
                findings += ScanFinding(
                    "Battery Health: ${battery.healthLabel}",
                    "${battery.levelPercent}% • ${battery.temperatureCelsius}°C • ${battery.voltageMv} mV",
                    FindingSeverity.GOOD
                )
            }
        }

        return ScanSummary(
            healthScore = score.coerceIn(15, 100),
            reclaimableBytes = storage.totalReclaimableAppBytes,
            ramUsedPercent = ram.usedPercent,
            batteryTempC = battery.temperatureCelsius,
            batteryLevel = battery.levelPercent,
            findings = findings,
            lastScanTimeMillis = System.currentTimeMillis()
        )
    }

    private fun dirSizeAndCount(dir: File?): Pair<Long, Int> {
        if (dir == null || !dir.exists()) return 0L to 0
        var total = 0L
        var count = 0
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.add(child)
                } else {
                    total += child.length()
                    count++
                }
            }
        }
        return total to count
    }

    private fun deleteChildren(dir: File): Long {
        if (!dir.exists()) return 0L
        var freed = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            if (child.isDirectory) {
                freed += deleteChildren(child)
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) {
                    freed += len
                }
            }
        }
        return freed
    }
}
