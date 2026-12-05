package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.formatBytes
import com.example.ui.DeviceUiState
import com.example.ui.components.BackgroundAppManagerCard
import com.example.ui.components.BeforeAfterRamCard
import com.example.ui.components.FeedbackSection
import com.example.ui.components.RamMonitorSparkline
import com.example.ui.components.RestartConfirmationDialog
import com.example.ui.components.RestartOptimizeCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.WarningAmber

enum class BoostFocus {
    STORAGE_ANALYZER,
    RAM_STORAGE,
    BATTERY
}

@Composable
fun RamAndBatteryScreen(
    uiState: DeviceUiState,
    selectedFocus: BoostFocus,
    onSelectFocus: (BoostFocus) -> Unit,
    onOptimizeRam: () -> Unit,
    onRefreshMetrics: () -> Unit,
    onScanSdFolder: (Uri) -> Unit,
    onOpenCacheCleaner: () -> Unit,
    onOpenScannedFiles: () -> Unit = {},
    onRefreshBackgroundApps: () -> Unit = {},
    onStopBackgroundApp: (String) -> Unit = {},
    onRequestRestartPhone: () -> Unit = {},
    onConfirmRestartAndOptimize: (() -> Unit) -> Unit = {},
    onCancelRestartDialog: () -> Unit = {},
    onCancelPendingRestart: () -> Unit = {},
    onDismissRestartNotice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ram = uiState.ram
    val battery = uiState.battery

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshMetrics()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (uiState.showRestartConfirmDialog) {
        RestartConfirmationDialog(
            isAccessibilityEnabled = uiState.isAccessibilityEnabled,
            onConfirmRestartAndOptimize = {
                onConfirmRestartAndOptimize {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                }
            },
            onCancel = onCancelRestartDialog
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("boost_focus_selector")
        ) {
            SegmentedButton(
                selected = selectedFocus == BoostFocus.STORAGE_ANALYZER,
                onClick = { onSelectFocus(BoostFocus.STORAGE_ANALYZER) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Default.SdStorage,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            ) {
                Text("Storage")
            }
            SegmentedButton(
                selected = selectedFocus == BoostFocus.RAM_STORAGE,
                onClick = { onSelectFocus(BoostFocus.RAM_STORAGE) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            ) {
                Text("RAM")
            }
            SegmentedButton(
                selected = selectedFocus == BoostFocus.BATTERY,
                onClick = { onSelectFocus(BoostFocus.BATTERY) },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Default.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            ) {
                Text("Battery")
            }
        }

        when (selectedFocus) {
            BoostFocus.STORAGE_ANALYZER -> {
                StorageAnalyzerScreen(
                    uiState = uiState,
                    onRefreshMetrics = onRefreshMetrics,
                    onScanSdFolder = onScanSdFolder,
                    onOpenCleaner = onOpenCacheCleaner,
                    onOpenScannedFiles = onOpenScannedFiles,
                    modifier = Modifier.weight(1f)
                )
            }
            BoostFocus.RAM_STORAGE -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "RAM Optimization",
                            subtitle = "Live RAM usage, background process control & restart optimization",
                            trailing = {
                                OutlinedButton(
                                    onClick = onRefreshMetrics,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Refresh")
                                }
                            }
                        )
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            ),
                            border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Memory,
                                                contentDescription = "RAM Monitor",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "${ram.usedPercent.toInt()}% RAM Used",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${formatBytes(ram.availableRamBytes)} available of ${formatBytes(ram.totalRamBytes)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (ram.isLowMemory || ram.usedPercent >= 85f) {
                                            DangerCoral.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = ram.pressureLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (ram.isLowMemory || ram.usedPercent >= 85f) {
                                                DangerCoral
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                LinearProgressIndicator(
                                    progress = { (ram.usedPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (ram.isLowMemory) DangerCoral else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TelemetryMiniStat(
                                        label = "TOTAL RAM",
                                        value = formatBytes(ram.totalRamBytes),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TelemetryMiniStat(
                                        label = "USED RAM",
                                        value = formatBytes(ram.usedRamBytes),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TelemetryMiniStat(
                                        label = "AVAILABLE",
                                        value = formatBytes(ram.availableRamBytes),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = onOptimizeRam,
                                    enabled = !uiState.isOptimizingRam,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("optimize_ram_button"),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    if (uiState.isOptimizingRam) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.RocketLaunch,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (uiState.isOptimizingRam) "Optimizing Memory..." else "Quick RAM Optimization")
                                }
                            }
                        }
                    }

                    uiState.lastRamOptimization?.let { optResult ->
                        item {
                            BeforeAfterRamCard(result = optResult)
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Live RAM Usage Monitor",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "LIVE • 3s poll",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanElectric
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                RamMonitorSparkline(samples = uiState.ramHistory)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "App Heap: ${formatBytes(ram.appHeapUsedBytes)} / ${formatBytes(ram.appHeapMaxBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Threshold: ${formatBytes(ram.lowMemoryThresholdBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        BackgroundAppManagerCard(
                            processes = uiState.backgroundProcesses,
                            isLoading = uiState.isLoadingBackgroundApps,
                            hasUsageAccess = uiState.hasUsageAccess,
                            onRefreshApps = onRefreshBackgroundApps,
                            onStopApp = onStopBackgroundApp,
                            onRequestUsageAccess = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                }
                            }
                        )
                    }

                    item {
                        RestartOptimizeCard(
                            pendingAudit = uiState.preferences.pendingRestartAudit,
                            lastReport = uiState.preferences.lastRestartReport,
                            noticeMessage = uiState.restartNoticeMessage,
                            onRequestRestart = onRequestRestartPhone,
                            onCancelPendingRestart = onCancelPendingRestart,
                            onDismissNotice = onDismissRestartNotice
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        FeedbackSection()
                    }
                }
            }
            BoostFocus.BATTERY -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Battery Monitor",
                            subtitle = "Live hardware sensors for charge, temperature & voltage",
                            trailing = {
                                OutlinedButton(
                                    onClick = onRefreshMetrics,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Refresh")
                                }
                            }
                        )
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.BatteryChargingFull,
                                                contentDescription = "Battery Level",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "${battery.levelPercent}% • ${battery.statusLabel}",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Source: ${battery.chargeSource} • ${battery.technology}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (battery.temperatureCelsius >= 41f) {
                                            DangerCoral.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = battery.thermalStatus,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (battery.temperatureCelsius >= 41f) {
                                                DangerCoral
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                LinearProgressIndicator(
                                    progress = { (battery.levelPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = when {
                                        battery.levelPercent <= 15 -> DangerCoral
                                        battery.levelPercent <= 35 -> WarningAmber
                                        else -> MaterialTheme.colorScheme.secondary
                                    },
                                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BatterySensorTile(
                                        icon = Icons.Default.DeviceThermostat,
                                        label = "TEMP",
                                        value = "${battery.temperatureCelsius}°C",
                                        subValue = "${battery.temperatureFahrenheit.toInt()}°F",
                                        modifier = Modifier.weight(1f)
                                    )
                                    BatterySensorTile(
                                        icon = Icons.Default.Bolt,
                                        label = "VOLTAGE",
                                        value = "${battery.voltageMv} mV",
                                        subValue = battery.currentNowMa?.let { "$it mA" } ?: "Live",
                                        modifier = Modifier.weight(1f)
                                    )
                                    BatterySensorTile(
                                        icon = Icons.Default.VerifiedUser,
                                        label = "HEALTH",
                                        value = battery.healthLabel,
                                        subValue = battery.technology,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        val saverIntent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                                        runCatching { context.startActivity(saverIntent) }.onFailure {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                                            }.onFailure {
                                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("battery_saver_settings_button"),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BatterySaver,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open System Battery Saver")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun BatterySensorTile(
    icon: ImageVector,
    label: String,
    value: String,
    subValue: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
