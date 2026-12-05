package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
    private var scrolledOnceForCurrent = false
    private var returnedToAppForSession = false

    private var launchRunnable: Runnable? = null
    private var advanceRunnable: Runnable? = null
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
                scrolledOnceForCurrent = false
                clearStepRunnables()

                val targetPkg = state.currentPackage
                val expectedIdx = state.currentIndex
                if (!targetPkg.isNullOrBlank()) {
                    val launchDelay = if (state.turboMode) 180L else 320L
                    val launchTask = Runnable {
                        launchAppInfo(targetPkg)
                    }
                    launchRunnable = launchTask
                    mainHandler.postDelayed(launchTask, launchDelay)

                    val timeoutMs = if (state.turboMode) 4200L else 6000L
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
                    mainHandler.postDelayed(hideTask, 650L)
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val state = CleaningOrchestrator.session.value
        if (!state.isActive || state.mode != CleaningMode.AUTOMATIC) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg == packageName) return
        val isSettingsPackage = activePkg.contains("settings", ignoreCase = true) ||
            activePkg == "com.miui.securitycenter" ||
            activePkg == "com.oplus.appdetail"
        if (!isSettingsPackage) return

        val now = System.currentTimeMillis()
        val cooldown = if (state.turboMode) 220L else 420L
        if (now - CleaningOrchestrator.lastAutoStepTimestamp < cooldown) return

        // Step 1: Look for "Clear cache" button directly if on Storage screen
        val clearMatch = findMatchWithClickableAncestor(
            root = root,
            exactOrPriorityLabels = listOf("Clear cache", "CLEAR CACHE", "Clear Cache")
        )
        if (clearMatch != null && !clickedClearForCurrent) {
            val (rawNode, clickable) = clearMatch
            CleaningOrchestrator.lastAutoStepTimestamp = now
            clickedClearForCurrent = true
            watchdogRunnable?.let { mainHandler.removeCallbacks(it) }

            val isEnabled = rawNode.isEnabled && clickable.isEnabled
            val nextStatus = if (isEnabled) {
                clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                CleaningOrchestrator.updateStepLabel("Cleared ${state.currentAppName}!")
                CleanedAppStatus.CLEANED
            } else {
                CleaningOrchestrator.updateStepLabel("${state.currentAppName} cache is 0 B")
                CleanedAppStatus.ALREADY_EMPTY
            }

            val advanceDelay = if (state.turboMode) 260L else 480L
            val nextTask = Runnable {
                CleaningOrchestrator.advanceToNext(nextStatus)
            }
            advanceRunnable = nextTask
            mainHandler.postDelayed(nextTask, advanceDelay)
            return
        }

        // Step 2: Otherwise look for "Storage & cache" or "Storage" on App Info screen
        if (!clickedStorageForCurrent && !clickedClearForCurrent) {
            val storageMatch = findMatchWithClickableAncestor(
                root = root,
                exactOrPriorityLabels = listOf(
                    "Storage & cache",
                    "Storage and cache",
                    "Storage usage",
                    "App storage",
                    "Internal storage",
                    "Storage"
                )
            )
            if (storageMatch != null) {
                CleaningOrchestrator.lastAutoStepTimestamp = now
                clickedStorageForCurrent = true
                CleaningOrchestrator.updateStepLabel("Opening Storage...")
                storageMatch.second.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return
            }

            if (!scrolledOnceForCurrent) {
                val scrollable = findScrollableNode(root)
                if (scrollable != null) {
                    CleaningOrchestrator.lastAutoStepTimestamp = now
                    scrolledOnceForCurrent = true
                    scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                }
            }
        }
    }

    private fun launchAppInfo(targetPackage: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", targetPackage, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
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
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
    }

    private fun clearPendingRunnables() {
        clearStepRunnables()
        finishHideRunnable?.let { mainHandler.removeCallbacks(it) }
    }

    private fun findMatchWithClickableAncestor(
        root: AccessibilityNodeInfo,
        exactOrPriorityLabels: List<String>
    ): Pair<AccessibilityNodeInfo, AccessibilityNodeInfo>? {
        for (label in exactOrPriorityLabels) {
            val matches = root.findAccessibilityNodeInfosByText(label)
            for (node in matches) {
                val txt = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val matchesCleanly = txt.equals(label, ignoreCase = true) ||
                    desc.equals(label, ignoreCase = true) ||
                    txt.contains(label, ignoreCase = true)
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
