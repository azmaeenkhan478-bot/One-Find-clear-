package com.example.service

import android.accessibilityservice.AccessibilityService
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "OneFindAccessibility"

class OneFindAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var serviceScope: CoroutineScope? = null
    private var floatingOverlay: FloatingCleaningOverlay? = null

    private var lastLaunchedIndex = -1
    private var clickedStorageForCurrent = false
    private var clickedClearForCurrent = false
    private var scrollAttemptsForCurrent = 0
    private var returnedToAppForSession = false

    private var launchRunnable: Runnable? = null
    private var advanceRunnable: Runnable? = null
    private var periodicScanRunnable: Runnable? = null
    private var watchdogRunnable: Runnable? = null
    private var finishHideRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = java.lang.ref.WeakReference(this)
        CleaningOrchestrator.isServiceConnected = true
        floatingOverlay = FloatingCleaningOverlay(this) {
            CleaningOrchestrator.cancelSession()
            returnToApp()
        }
        serviceScope?.cancel()
        serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).apply {
            launch {
                CleaningOrchestrator.session.collect { session ->
                    handleSessionChange(session)
                }
            }
        }
        Log.d(TAG, "Accessibility service connected with Floating Overlay.")
    }

    override fun onDestroy() {
        activeInstance = null
        clearPendingRunnables()
        floatingOverlay?.hide()
        floatingOverlay = null
        serviceScope?.cancel()
        serviceScope = null
        CleaningOrchestrator.isServiceConnected = false
        super.onDestroy()
    }

    override fun onInterrupt() {
        CleaningOrchestrator.cancelSession()
        floatingOverlay?.hide()
    }

    private fun handleSessionChange(state: CleaningSessionState) {
        if (state.isActive && state.mode == CleaningMode.AUTOMATIC) {
            returnedToAppForSession = false
            finishHideRunnable?.let { mainHandler.removeCallbacks(it) }
            floatingOverlay?.showOrUpdate(state)

            if (state.currentIndex != lastLaunchedIndex) {
                lastLaunchedIndex = state.currentIndex
                clickedStorageForCurrent = false
                clickedClearForCurrent = false
                scrollAttemptsForCurrent = 0
                CleaningOrchestrator.lastAutoStepTimestamp = 0L
                clearStepRunnables()

                val targetPkg = state.currentPackage
                val expectedIdx = state.currentIndex
                if (!targetPkg.isNullOrBlank()) {
                    CleaningOrchestrator.updateStepLabel("Opening App Info...")
                    val launchDelay = if (state.turboMode) 150L else 280L
                    val launchTask = Runnable {
                        launchAppInfo(targetPkg)
                        schedulePeriodicUiScan(expectedIdx, state.turboMode)
                    }
                    launchRunnable = launchTask
                    mainHandler.postDelayed(launchTask, launchDelay)

                    val timeoutMs = if (state.turboMode) 5200L else 7200L
                    val timeoutTask = Runnable {
                        val current = CleaningOrchestrator.session.value
                        if (current.isActive &&
                            current.mode == CleaningMode.AUTOMATIC &&
                            current.currentIndex == expectedIdx &&
                            !clickedClearForCurrent
                        ) {
                            CleaningOrchestrator.updateStepLabel("Skipped ${current.currentAppName}")
                            CleaningOrchestrator.advanceToNext(CleanedAppStatus.SKIPPED)
                        }
                    }
                    watchdogRunnable = timeoutTask
                    mainHandler.postDelayed(timeoutTask, timeoutMs)
                }
            }
        } else if (!state.isActive && (state.isFinished || state.wasCancelled)) {
            clearPendingRunnables()
            lastLaunchedIndex = -1

            if (!returnedToAppForSession) {
                returnedToAppForSession = true
                if (state.isFinished) {
                    floatingOverlay?.showOrUpdate(state)
                    val hideTask = Runnable {
                        floatingOverlay?.hide()
                        returnToApp()
                    }
                    finishHideRunnable = hideTask
                    mainHandler.postDelayed(hideTask, 950L)
                } else {
                    floatingOverlay?.hide()
                    returnToApp()
                }
            }
        } else {
            clearPendingRunnables()
            lastLaunchedIndex = -1
            floatingOverlay?.hide()
        }
    }

    private fun schedulePeriodicUiScan(expectedIndex: Int, turboMode: Boolean) {
        val intervalMs = if (turboMode) 450L else 680L
        val task = object : Runnable {
            override fun run() {
                val current = CleaningOrchestrator.session.value
                if (!current.isActive ||
                    current.mode != CleaningMode.AUTOMATIC ||
                    current.currentIndex != expectedIndex ||
                    clickedClearForCurrent
                ) {
                    return
                }
                inspectAndAutomateActiveWindow()
                mainHandler.postDelayed(this, intervalMs)
            }
        }
        periodicScanRunnable = task
        mainHandler.postDelayed(task, intervalMs)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        inspectAndAutomateActiveWindow()
    }

    private fun inspectAndAutomateActiveWindow() {
        val state = CleaningOrchestrator.session.value
        if (!state.isActive || state.mode != CleaningMode.AUTOMATIC || clickedClearForCurrent) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg == packageName) return

        val isSettingsPackage = activePkg.contains("settings", ignoreCase = true) ||
            activePkg == "com.miui.securitycenter" ||
            activePkg == "com.oplus.appdetail" ||
            activePkg == "com.coloros.appdetail"
        if (!isSettingsPackage) return

        val now = System.currentTimeMillis()
        val cooldown = if (state.turboMode) 180L else 320L
        if (now - CleaningOrchestrator.lastAutoStepTimestamp < cooldown) return

        // Step 1: Locate and click ONLY "Clear cache" (never Clear storage / Clear data).
        val clearMatch = findSafeNodeWithClickableAncestor(
            root = root,
            priorityLabels = listOf("Clear cache", "CLEAR CACHE", "Clear Cache"),
            forbiddenSubstrings = listOf("data", "storage", "all", "manage", "space")
        )
        if (clearMatch != null) {
            val (rawNode, clickable) = clearMatch
            CleaningOrchestrator.lastAutoStepTimestamp = now
            clickedClearForCurrent = true
            watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
            periodicScanRunnable?.let { mainHandler.removeCallbacks(it) }

            val targetPkg = state.currentPackage.orEmpty()
            val cacheBefore = state.currentCacheBytes
            val isEnabled = rawNode.isEnabled && clickable.isEnabled

            if (isEnabled) {
                CleaningOrchestrator.updateStepLabel("Clicking Clear cache...")
                clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                val verifyDelay = if (state.turboMode) 320L else 520L
                val nextTask = Runnable {
                    // Attempt optional confirmation button if OEM Settings prompted specifically for cache clear
                    handleOptionalCacheConfirmDialog()
                    val afterBytes = measurePackageCacheBytes(targetPkg)
                    val measuredFreed = if (afterBytes != null && cacheBefore > 0L) {
                        (cacheBefore - afterBytes).coerceAtLeast(0L)
                    } else {
                        cacheBefore
                    }
                    CleaningOrchestrator.updateStepLabel("Cleared ${state.currentAppName}!")
                    CleaningOrchestrator.advanceToNext(
                        status = CleanedAppStatus.CLEANED,
                        freedBytesOverride = measuredFreed
                    )
                }
                advanceRunnable = nextTask
                mainHandler.postDelayed(nextTask, verifyDelay)
            } else {
                CleaningOrchestrator.updateStepLabel("${state.currentAppName} cache is 0 B")
                val nextTask = Runnable {
                    CleaningOrchestrator.advanceToNext(
                        status = CleanedAppStatus.ALREADY_EMPTY,
                        freedBytesOverride = 0L
                    )
                }
                advanceRunnable = nextTask
                mainHandler.postDelayed(nextTask, if (state.turboMode) 180L else 300L)
            }
            return
        }

        // Step 2: Otherwise locate and click "Storage & cache" or "Storage" on the App Info page.
        if (!clickedStorageForCurrent) {
            val storageMatch = findSafeNodeWithClickableAncestor(
                root = root,
                priorityLabels = listOf(
                    "Storage & cache",
                    "Storage and cache",
                    "Storage usage",
                    "App storage",
                    "Internal storage",
                    "Storage"
                ),
                forbiddenSubstrings = listOf("clear", "delete", "manage", "uninstall", "data usage")
            )
            if (storageMatch != null) {
                CleaningOrchestrator.lastAutoStepTimestamp = now
                clickedStorageForCurrent = true
                CleaningOrchestrator.updateStepLabel("Opening Storage & cache...")
                storageMatch.second.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return
            }

            if (scrollAttemptsForCurrent < 3) {
                val scrollable = findScrollableNode(root)
                if (scrollable != null) {
                    CleaningOrchestrator.lastAutoStepTimestamp = now
                    scrollAttemptsForCurrent++
                    CleaningOrchestrator.updateStepLabel("Scanning App Info...")
                    scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                }
            }
        }
    }

    private fun handleOptionalCacheConfirmDialog() {
        val root = rootInActiveWindow ?: return
        val mentionsCacheOnly = root.findAccessibilityNodeInfosByText("cache")
            .any { node ->
                val t = node.text?.toString().orEmpty()
                t.contains("cache", ignoreCase = true) && !t.contains("app data", ignoreCase = true)
            }
        if (!mentionsCacheOnly) return

        val okBtn = findSafeNodeWithClickableAncestor(
            root = root,
            priorityLabels = listOf("OK", "Clear cache", "Clear"),
            forbiddenSubstrings = listOf("data", "storage", "cancel", "delete all")
        )
        okBtn?.second?.takeIf { it.isEnabled }?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun measurePackageCacheBytes(packageName: String): Long? {
        if (packageName.isBlank() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return null
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), this.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), this.packageName)
        }
        if (mode != AppOpsManager.MODE_ALLOWED) return null

        return runCatching {
            val statsMgr = getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            statsMgr.queryStatsForPackage(appInfo.storageUuid, packageName, Process.myUserHandle()).cacheBytes
        }.getOrNull()
    }

    private fun launchAppInfo(targetPackage: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", targetPackage, null)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        runCatching { startActivity(intent) }
            .onFailure { Log.e(TAG, "Failed to open App Info for $targetPackage", it) }
    }

    private fun returnToApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        runCatching { startActivity(intent) }
    }

    private fun clearStepRunnables() {
        launchRunnable?.let { mainHandler.removeCallbacks(it) }
        advanceRunnable?.let { mainHandler.removeCallbacks(it) }
        periodicScanRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
    }

    private fun clearPendingRunnables() {
        clearStepRunnables()
        finishHideRunnable?.let { mainHandler.removeCallbacks(it) }
    }

    private fun findSafeNodeWithClickableAncestor(
        root: AccessibilityNodeInfo,
        priorityLabels: List<String>,
        forbiddenSubstrings: List<String>
    ): Pair<AccessibilityNodeInfo, AccessibilityNodeInfo>? {
        for (label in priorityLabels) {
            val matches = root.findAccessibilityNodeInfosByText(label)
            for (node in matches) {
                val txt = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val combined = "$txt $desc".trim()
                val isForbidden = forbiddenSubstrings.any { bad ->
                    combined.contains(bad, ignoreCase = true)
                }
                if (isForbidden) continue

                val matchesCleanly = txt.equals(label, ignoreCase = true) ||
                    desc.equals(label, ignoreCase = true) ||
                    (txt.contains(label, ignoreCase = true) && txt.length <= label.length + 14)
                if (!matchesCleanly) continue

                val clickable = findClickableAncestor(node) ?: continue
                return node to clickable
            }
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollableNode(child)
            if (found != null) return found
        }
        return null
    }

    companion object {
        private var activeInstance: java.lang.ref.WeakReference<OneFindAccessibilityService>? = null

        fun openSystemPowerMenu(): Boolean {
            val service = activeInstance?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }

        fun isEnabled(context: Context): Boolean {
            val expectedComponent = "${context.packageName}/${OneFindAccessibilityService::class.java.name}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val service = splitter.next()
                if (service.equals(expectedComponent, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }
    }
}
