package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.InstalledAppEntry
import com.example.data.formatBytes
import com.example.service.CleanedAppReportItem
import com.example.service.CleanedAppStatus
import com.example.service.CleaningMode
import com.example.service.CleaningPromptPreference
import com.example.service.CleaningSessionState
import com.example.ui.DeviceUiState
import com.example.ui.components.AppIconImage
import com.example.ui.components.ProBadge
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ProGold
import com.example.ui.theme.WarningAmber

@Composable
fun PhoneCacheCleanerScreen(
    uiState: DeviceUiState,
    onRefreshApps: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleApp: (String) -> Unit,
    onSelectAll: (Set<String>) -> Unit,
    onUnselectAll: () -> Unit,
    onSetShowOnlyCached: (Boolean) -> Unit,
    onSetLargeCacheOnly: (Boolean) -> Unit,
    onOpenModeOptions: () -> Unit,
    onRequestClearCache: () -> Unit,
    onConfirmCleaningDialog: (CleaningMode, Boolean, CleaningPromptPreference) -> Unit,
    onDismissCleaningDialog: () -> Unit,
    onDismissAccessibilityConsent: (Boolean) -> Unit,
    onFallbackManualMode: () -> Unit,
    onAdvanceManualStep: () -> Unit,
    onCancelSession: () -> Unit,
    onDismissProgressWindow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showSavedFinalReportDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cachedAppsCount = remember(uiState.installedApps) {
        uiState.installedApps.count { it.cacheBytes > 0L }
    }
    val largeCacheCount = remember(uiState.installedApps) {
        uiState.installedApps.count { it.isLargeCache }
    }

    val displayedApps = remember(
        uiState.installedApps,
        uiState.largeCacheOnly,
        uiState.showOnlyCachedApps,
        uiState.hasUsageAccess
    ) {
        when {
            uiState.largeCacheOnly -> uiState.installedApps.filter { it.isLargeCache }
            uiState.showOnlyCachedApps && uiState.hasUsageAccess && uiState.installedApps.any { it.cacheBytes > 0L } ->
                uiState.installedApps.filter { it.cacheBytes > 0L }
            else -> uiState.installedApps
        }
    }

    val session = uiState.cleaningSession

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Smart Cache Cleaner Header Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Cache Cleaner",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.hasUsageAccess) {
                                    "Cache Found: ${formatBytes(uiState.totalInstalledCacheBytes)} ($cachedAppsCount apps)"
                                } else {
                                    "${uiState.installedApps.size} apps • Grant Usage Access for cache MB/GB"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyanElectric
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = {
                                    if (!uiState.isAccessibilityEnabled) {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                        }
                                    } else {
                                        onOpenModeOptions()
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (uiState.isAccessibilityEnabled) {
                                    EmeraldMint.copy(alpha = 0.16f)
                                } else {
                                    WarningAmber.copy(alpha = 0.14f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.isAccessibilityEnabled) {
                                        EmeraldMint.copy(alpha = 0.5f)
                                    } else {
                                        WarningAmber.copy(alpha = 0.45f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoMode,
                                        contentDescription = "Auto Clean Status",
                                        tint = if (uiState.isAccessibilityEnabled) EmeraldMint else WarningAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (uiState.isAccessibilityEnabled) "Auto Ready" else "Enable Auto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (uiState.isAccessibilityEnabled) EmeraldMint else WarningAmber
                                    )
                                }
                            }

                            IconButton(
                                onClick = onRefreshApps,
                                modifier = Modifier.testTag("refresh_apps_cache_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Apps",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (!uiState.hasUsageAccess) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = WarningAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Usage Access Required for Per-App Cache",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WarningAmber
                                    )
                                    Text(
                                        text = "Grant Usage Access to scan which apps have accumulated cache in MB/GB.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        }
                                    },
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Grant")
                                }
                            }
                        }
                    }

                    if (uiState.lastFinalReport != null && !session.isActive && !session.isFinished && !session.wasCancelled) {
                        val lastReport = uiState.lastFinalReport
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = { showSavedFinalReportDialog = true },
                            shape = MaterialTheme.shapes.medium,
                            color = EmeraldMint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Assessment,
                                        contentDescription = null,
                                        tint = EmeraldMint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Last Clean: ${formatBytes(lastReport.cleanedBytesTotal)} freed (${lastReport.completedCount}/${lastReport.totalCount} apps)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldMint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Final Report",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanElectric
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Filter Chips: With Cache / Large Cache / All Apps
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = uiState.showOnlyCachedApps && !uiState.largeCacheOnly,
                            onClick = { onSetShowOnlyCached(true) },
                            label = { Text("With Cache ($cachedAppsCount)") }
                        )
                        FilterChip(
                            selected = uiState.largeCacheOnly,
                            onClick = { onSetLargeCacheOnly(true) },
                            label = { Text("Large ($largeCacheCount)") }
                        )
                        FilterChip(
                            selected = !uiState.showOnlyCachedApps && !uiState.largeCacheOnly,
                            onClick = { onSetShowOnlyCached(false) },
                            label = { Text("All (${uiState.installedApps.size})") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSelectAll(displayedApps.map { it.packageName }.toSet())
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("select_all_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Select All")
                        }
                        OutlinedButton(
                            onClick = onUnselectAll,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("unselect_all_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Deselect,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unselect All")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (uiState.isLoadingApps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (displayedApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldMint,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                uiState.largeCacheOnly -> "No apps currently exceed 10 MB cache."
                                uiState.showOnlyCachedApps && uiState.hasUsageAccess -> "All detected app caches are clean!"
                                else -> "No user launcher apps found."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(displayedApps, key = { it.packageName }) { app ->
                        InstalledAppCacheRow(
                            app = app,
                            onToggle = { onToggleApp(app.packageName) }
                        )
                    }
                }
            }

            // Bottom Clean Bar: Primary Clean button + Mode Options button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRequestClearCache,
                    enabled = uiState.selectedInstalledApps.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("clear_app_cache_button"),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.selectedInstalledApps.isEmpty()) {
                            "Select Apps to Clean"
                        } else {
                            "Clean (${uiState.selectedInstalledApps.size} • ${formatBytes(uiState.selectedInstalledCacheBytes)})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedIconButton(
                    onClick = onOpenModeOptions,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("cleaning_mode_options_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Cleaning Mode Options",
                        tint = CyanElectric
                    )
                }
            }
        }
    }

    // Mode Selection & Confirmation Dialog
    if (uiState.showCleaningModeDialog) {
        CleaningModeConfirmDialog(
            initialMode = uiState.preferences.preferredMode,
            initialTurbo = uiState.preferences.turboMode,
            initialPromptPref = uiState.preferences.promptPreference,
            selectedCount = uiState.selectedInstalledApps.size,
            selectedBytes = uiState.selectedInstalledCacheBytes,
            onDismiss = onDismissCleaningDialog,
            onConfirm = onConfirmCleaningDialog
        )
    }

    // Accessibility Consent Disclosure Dialog
    if (uiState.showAccessibilityConsentDialog) {
        AlertDialog(
            onDismissRequest = { onDismissAccessibilityConsent(true) },
            icon = {
                Icon(
                    imageVector = Icons.Default.AccessibilityNew,
                    contentDescription = null,
                    tint = CyanElectric
                )
            },
            title = { Text("Enable Automatic Cache Cleaning") },
            text = {
                Text(
                    "To automatically navigate between App Info -> Storage -> Clear Cache and show the live Floating Progress Window over System Settings, enable 'One Find Clear Auto Cleaner' in Accessibility Settings. Once enabled and you return here, cleaning starts automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissAccessibilityConsent(false)
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    },
                    modifier = Modifier.testTag("open_accessibility_settings_button")
                ) {
                    Text("Enable Accessibility")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onDismissAccessibilityConsent(true) }) {
                        Text("Cancel")
                    }
                    TextButton(onClick = onFallbackManualMode) {
                        Text("Manual Mode")
                    }
                }
            }
        )
    }

    // Active Progress Window OR Final Report Dialog
    if (session.isActive) {
        ActiveCleaningProgressDialog(
            session = session,
            onOpenCurrentAppInfo = {
                val pkg = session.currentPackage ?: return@ActiveCleaningProgressDialog
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", pkg, null)
                }
                runCatching { context.startActivity(intent) }
            },
            onNextManual = onAdvanceManualStep,
            onCancel = onCancelSession
        )
    } else if (session.isFinished || session.wasCancelled) {
        FinalCleaningReportDialog(
            session = session,
            onDismiss = onDismissProgressWindow
        )
    } else if (showSavedFinalReportDialog && uiState.lastFinalReport != null) {
        FinalCleaningReportDialog(
            session = uiState.lastFinalReport,
            onDismiss = { showSavedFinalReportDialog = false }
        )
    }
}

@Composable
private fun InstalledAppCacheRow(
    app: InstalledAppEntry,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ),
        border = BorderStroke(
            1.dp,
            if (app.isSelected) CyanElectric.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = app.isSelected,
                onCheckedChange = { onToggle() }
            )
            AppIconImage(
                packageName = app.packageName,
                contentDescription = app.appName,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isLargeCache) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = WarningAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "LARGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${app.appGroup} • App ${formatBytes(app.apkSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (app.isCacheKnown) formatBytes(app.cacheBytes) else "Grant Access",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = when {
                        !app.isCacheKnown -> WarningAmber
                        app.cacheBytes > 0L -> CyanElectric
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = if (app.isCacheKnown) "Cache" else "Unknown",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CleaningModeConfirmDialog(
    initialMode: CleaningMode,
    initialTurbo: Boolean,
    initialPromptPref: CleaningPromptPreference,
    selectedCount: Int,
    selectedBytes: Long,
    onDismiss: () -> Unit,
    onConfirm: (CleaningMode, Boolean, CleaningPromptPreference) -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }
    var turbo by remember { mutableStateOf(initialTurbo) }
    var promptPref by remember { mutableStateOf(initialPromptPref) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Clean $selectedCount App(s)")
                Text(
                    text = "Estimated Cache: ${formatBytes(selectedBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyanElectric
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose Cleaning Mode:",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { mode = CleaningMode.AUTOMATIC },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = mode == CleaningMode.AUTOMATIC,
                        onClick = { mode = CleaningMode.AUTOMATIC }
                    )
                    Column {
                        Text("Automatic Mode (Recommended)", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Auto-opens App Info -> Storage -> Clear Cache with live Floating Window",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { mode = CleaningMode.MANUAL },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = mode == CleaningMode.MANUAL,
                        onClick = { mode = CleaningMode.MANUAL }
                    )
                    Column {
                        Text("Manual Mode", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Opens each app's App Info screen for manual Clear Cache",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = ProGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Turbo Mode", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = turbo, onCheckedChange = { turbo = it })
                }

                Text(
                    text = "Confirmation Preference:",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = promptPref == CleaningPromptPreference.ASK_EVERY_TIME,
                        onClick = { promptPref = CleaningPromptPreference.ASK_EVERY_TIME },
                        label = { Text("Ask Every Time") }
                    )
                    FilterChip(
                        selected = promptPref == CleaningPromptPreference.DONT_ASK_AGAIN,
                        onClick = { promptPref = CleaningPromptPreference.DONT_ASK_AGAIN },
                        label = { Text("Don't Ask Again") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(mode, turbo, promptPref) },
                modifier = Modifier.testTag("confirm_cleaning_ok_button")
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_cleaning_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ActiveCleaningProgressDialog(
    session: CleaningSessionState,
    onOpenCurrentAppInfo: () -> Unit,
    onNextManual: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (session.mode == CleaningMode.AUTOMATIC) {
                        "Clear Cache"
                    } else {
                        "Clear Cache (Manual)"
                    }
                )
                if (session.turboMode) {
                    ProBadge(text = "TURBO")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(68.dp),
                        color = CyanElectric,
                        strokeWidth = 3.dp
                    )
                    val pkg = session.currentPackage.orEmpty()
                    if (pkg.isNotBlank()) {
                        AppIconImage(
                            packageName = pkg,
                            contentDescription = session.currentAppName,
                            size = 44.dp
                        )
                    }
                }

                Text(
                    text = session.currentAppName.ifBlank { "Preparing..." },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${session.currentStepDisplayNumber}/${session.totalCount}  •  ${session.progressPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanElectric
                )
                LinearProgressIndicator(
                    progress = { session.progressFraction.coerceAtLeast(0.05f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CyanElectric,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
                Text(
                    text = "Cache Before: ${formatBytes(session.currentCacheBytes)} • Queue Total ${formatBytes(session.totalInitialCacheBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = EmeraldMint.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Total Cleared: ${formatBytes(session.cleanedBytesTotal)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldMint,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = if (session.mode == CleaningMode.AUTOMATIC) {
                        "${session.currentStepLabel}\nRight-edge floating progress window active over Settings."
                    } else {
                        session.currentStepLabel
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (session.mode == CleaningMode.MANUAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenCurrentAppInfo,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("App Info")
                        }
                        Button(
                            onClick = onNextManual,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Next")
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onCancel,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WarningAmber),
                modifier = Modifier.testTag("cancel_cleaning_progress_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun FinalCleaningReportDialog(
    session: CleaningSessionState,
    onDismiss: () -> Unit
) {
    val cleanedCount = session.reportItems.count {
        it.status == CleanedAppStatus.CLEANED || it.status == CleanedAppStatus.MANUAL_DONE
    }
    val emptyCount = session.reportItems.count { it.status == CleanedAppStatus.ALREADY_EMPTY }
    val skippedCount = session.reportItems.count { it.status == CleanedAppStatus.SKIPPED }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (session.wasCancelled) "Clear Cache Stopped" else "Clear Cache Complete",
                    style = MaterialTheme.typography.titleLarge
                )
                if (session.turboMode) {
                    ProBadge(text = "TURBO")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = EmeraldMint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (session.wasCancelled) Icons.Default.VerifiedUser else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (session.wasCancelled) WarningAmber else EmeraldMint,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "TOTAL CACHE CLEARED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatBytes(session.cleanedBytesTotal),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldMint
                        )
                        Text(
                            text = "Before: ${formatBytes(session.totalInitialCacheBytes)} • ${session.completedCount}/${session.totalCount} apps • ${session.durationSeconds}s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Breakdown Counts Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportMiniPill("Cleared", "$cleanedCount", EmeraldMint, Modifier.weight(1f))
                    ReportMiniPill("Empty", "$emptyCount", CyanElectric, Modifier.weight(1f))
                    ReportMiniPill("Skipped", "$skippedCount", WarningAmber, Modifier.weight(1f))
                }

                if (session.reportItems.isNotEmpty()) {
                    Text(
                        text = "App Breakdown",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        session.reportItems.forEach { item ->
                            ReportAppRow(item = item)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("final_report_done_button")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun ReportMiniPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = color.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportAppRow(item: CleanedAppReportItem) {
    val (statusLabel, statusColor) = when (item.status) {
        CleanedAppStatus.CLEANED -> formatBytes(item.freedBytes) to EmeraldMint
        CleanedAppStatus.MANUAL_DONE -> formatBytes(item.freedBytes) to EmeraldMint
        CleanedAppStatus.ALREADY_EMPTY -> "0 B" to CyanElectric
        CleanedAppStatus.SKIPPED -> "Skipped" to WarningAmber
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(
            packageName = item.packageName,
            contentDescription = item.appName,
            size = 28.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.appName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = statusColor
        )
    }
}
