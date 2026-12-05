package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.formatBytes
import com.example.ui.DeviceUiState
import com.example.ui.components.AppIconImage
import com.example.ui.components.WeeklyCleaningBarChart
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ToolboxSubTab(val label: String) {
    JUNK("Junk"),
    DUPLICATES("Duplicates"),
    LARGE_FILES("Large Files"),
    PHOTOS("Photos"),
    APP_MANAGER("Apps"),
    PRIVACY("Privacy"),
    WEEKLY_REPORT("Weekly Report")
}

@Composable
fun ToolboxScreen(
    uiState: DeviceUiState,
    selectedTab: ToolboxSubTab,
    onSelectTab: (ToolboxSubTab) -> Unit,
    onToggleJunkCategory: (String) -> Unit,
    onCleanJunk: () -> Unit,
    onScanSafFolder: (Uri) -> Unit,
    onToggleSafFile: (String) -> Unit,
    onDeleteSelectedSafFiles: () -> Unit,
    onDeleteSpecificSafUris: (List<String>, String) -> Unit,
    onInspectPickedPhotos: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier
) {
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
            Text(
                text = "Device Toolbox",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Junk, Duplicates, Large Files, Photos, Apps, Privacy & Reports",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("toolbox_tab_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolboxSubTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        ToolboxSubTab.JUNK -> Icons.Default.CleaningServices
                        ToolboxSubTab.DUPLICATES -> Icons.Default.ContentCopy
                        ToolboxSubTab.LARGE_FILES -> Icons.Default.InsertDriveFile
                        ToolboxSubTab.PHOTOS -> Icons.Default.PhotoLibrary
                        ToolboxSubTab.APP_MANAGER -> Icons.Default.Apps
                        ToolboxSubTab.PRIVACY -> Icons.Default.PrivacyTip
                        ToolboxSubTab.WEEKLY_REPORT -> Icons.Default.BarChart
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(tab.label) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                ToolboxSubTab.JUNK -> JunkCleanerTabContent(
                    uiState = uiState,
                    onToggleCategory = onToggleJunkCategory,
                    onCleanJunk = onCleanJunk,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.DUPLICATES -> DuplicateFinderTabContent(
                    uiState = uiState,
                    onScanFolder = onScanSafFolder,
                    onDeleteUris = onDeleteSpecificSafUris,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.LARGE_FILES -> LargeFilesTabContent(
                    uiState = uiState,
                    onScanFolder = onScanSafFolder,
                    onToggleSafFile = onToggleSafFile,
                    onDeleteSelected = onDeleteSelectedSafFiles,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.PHOTOS -> PhotoCleanerTabContent(
                    uiState = uiState,
                    onScanFolder = onScanSafFolder,
                    onInspectPickedPhotos = onInspectPickedPhotos,
                    onDeleteSafPhotos = onDeleteSpecificSafUris,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.APP_MANAGER -> AppManagerTabContent(
                    uiState = uiState,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.PRIVACY -> PrivacyCheckTabContent(
                    uiState = uiState,
                    modifier = Modifier.weight(1f)
                )
                ToolboxSubTab.WEEKLY_REPORT -> WeeklyReportTabContent(
                    uiState = uiState,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AppManagerTabContent(
    uiState: DeviceUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var sortBySize by remember { mutableStateOf(true) }

    val apps = remember(uiState.installedApps, search, sortBySize) {
        uiState.installedApps
            .filter {
                search.isBlank() || it.appName.contains(search, ignoreCase = true) ||
                    it.packageName.contains(search, ignoreCase = true)
            }
            .let { list ->
                if (sortBySize) list.sortedByDescending { it.apkSizeBytes + it.cacheBytes }
                else list.sortedBy { it.appName.lowercase() }
            }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium
            )
            FilterChip(
                selected = sortBySize,
                onClick = { sortBySize = !sortBySize },
                label = { Text(if (sortBySize) "By Size" else "A-Z") }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(apps, key = { it.packageName }) { app ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(
                            packageName = app.packageName,
                            contentDescription = app.appName,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "v${app.versionName} • ${formatBytes(app.apkSizeBytes + app.cacheBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", app.packageName, null)
                            }
                            runCatching { context.startActivity(intent) }
                        }) {
                            Icon(Icons.Default.Settings, contentDescription = "App Info", tint = CyanElectric)
                        }
                        IconButton(onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", app.packageName, null)
                            }
                            runCatching { context.startActivity(intent) }
                        }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Manage or Uninstall ${app.appName}", tint = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacyCheckTabContent(
    uiState: DeviceUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sensitiveApps = remember(uiState.installedApps) {
        uiState.installedApps
            .filter { it.grantedSensitivePermissions.isNotEmpty() }
            .sortedByDescending { it.grantedSensitivePermissions.size }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Privacy Check", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${sensitiveApps.size} app(s) hold granted sensitive permissions (Camera, Mic, Location, Contacts, or SMS). Tap Review to adjust in System Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(sensitiveApps, key = { it.packageName }) { app ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app.packageName, app.appName, size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${app.grantedSensitivePermissions.size} sensitive permission(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                        }
                        AssistChip(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            label = { Text("Review") }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        app.grantedSensitivePermissions.forEach { perm ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = WarningAmber.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = perm,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyReportTabContent(
    uiState: DeviceUiState,
    modifier: Modifier = Modifier
) {
    val totalWeekBytes = remember(uiState.weeklyBars) {
        uiState.weeklyBars.sumOf { it.bytesFreed }
    }
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Weekly Cleaning Report", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "7-Day Space Reclaimed: ${formatBytes(totalWeekBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldMint
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = EmeraldMint.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${uiState.preferences.cleaningHistory.size} SESSIONS",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldMint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyCleaningBarChart(bars = uiState.weeklyBars)
                }
            }
        }

        if (uiState.preferences.cleaningHistory.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = "No cleaning sessions recorded yet. Clean app cache, junk, duplicates, or RAM to populate your 7-day history!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.preferences.cleaningHistory.take(15)) { record ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(record.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${dateFormat.format(Date(record.timestampMillis))} • ${record.itemsCount} item(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatBytes(record.bytesFreed),
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldMint
                        )
                    }
                }
            }
        }
    }
}
