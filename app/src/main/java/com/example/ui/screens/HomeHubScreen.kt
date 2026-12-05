package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AppShortcut
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScanPhase
import com.example.data.formatBytes
import com.example.ui.DeviceUiState
import com.example.ui.components.ProBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.DustbinAuroraMint
import com.example.ui.theme.DustbinCyanEdge
import com.example.ui.theme.DustbinDeepMidnight
import com.example.ui.theme.DustbinVioletGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ProGold

@Composable
fun HomeHubScreen(
    uiState: DeviceUiState,
    onOpenCacheCleaner: () -> Unit,
    onOpenRamStorage: () -> Unit,
    onOpenBattery: () -> Unit,
    onRunOneTapScan: () -> Unit,
    onOpenScanDetails: () -> Unit,
    onOpenSdCleaner: () -> Unit,
    onOpenDefaultsCleaner: () -> Unit,
    onOpenAppGroups: () -> Unit,
    onOpenUpgradePro: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenWeeklyReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScanning = uiState.scanPhase != ScanPhase.IDLE && uiState.scanPhase != ScanPhase.COMPLETED
    val healthScore = uiState.scanSummary.healthScore
    val cacheDisplayBytes = maxOf(uiState.totalInstalledCacheBytes, uiState.storage.totalReclaimableAppBytes)
    val largeCacheCount = uiState.installedApps.count { it.isLargeCache }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Ultra-Quality Brand Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val headerPulseTransition = rememberInfiniteTransition(label = "home_dustbin_halo")
                    val headerHalo by headerPulseTransition.animateFloat(
                        initialValue = 0.65f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "header_halo_alpha"
                    )
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = DustbinDeepMidnight,
                        border = BorderStroke(
                            1.8.dp,
                            Brush.linearGradient(
                                listOf(
                                    DustbinCyanEdge.copy(alpha = headerHalo),
                                    DustbinVioletGlow,
                                    DustbinAuroraMint.copy(alpha = headerHalo)
                                )
                            )
                        )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dustbin_unique_1796472746717),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isScanning) {
                                "Optimizing & scanning..."
                            } else {
                                "${formatBytes(uiState.storage.freeBytes)} Free • ${uiState.storage.pressureLabel}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    onClick = onOpenScanDetails,
                    shape = RoundedCornerShape(50),
                    color = EmeraldMint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$healthScore",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmeraldMint
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "/100",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2x2 Compact Square Quick-Action Grid (~1 inch square tiles)
            Column(
                modifier = Modifier.widthIn(max = 312.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SquareFeatureTile(
                        title = stringResource(R.string.tile_smart_cleaner),
                        metric = if (cacheDisplayBytes > 0L) {
                            formatBytes(cacheDisplayBytes)
                        } else {
                            "${uiState.storage.usedPercent.toInt()}% Used"
                        },
                        progress = (uiState.storage.usedPercent / 100f).coerceIn(0.1f, 1f),
                        icon = Icons.Default.CleaningServices,
                        accentColor = CyanElectric,
                        isHighlighted = uiState.scanPhase == ScanPhase.SCANNING_CACHE ||
                            uiState.scanPhase == ScanPhase.SCANNING_STORAGE,
                        onClick = onOpenCacheCleaner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("square_card_smart_cleaner")
                    )

                    SquareFeatureTile(
                        title = stringResource(R.string.tile_ram_storage),
                        metric = "${uiState.ram.usedPercent.toInt()}% • ${formatBytes(uiState.storage.freeBytes)}",
                        progress = (uiState.ram.usedPercent / 100f).coerceIn(0.1f, 1f),
                        icon = Icons.Default.Memory,
                        accentColor = Color(0xFF4C9AFF),
                        isHighlighted = uiState.scanPhase == ScanPhase.SCANNING_RAM,
                        onClick = onOpenRamStorage,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("square_card_ram_storage")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SquareFeatureTile(
                        title = stringResource(R.string.tile_battery),
                        metric = "${uiState.battery.levelPercent}% • ${uiState.battery.temperatureCelsius}°C",
                        progress = (uiState.battery.levelPercent / 100f).coerceIn(0.05f, 1f),
                        icon = Icons.Default.BatteryChargingFull,
                        accentColor = if (uiState.battery.temperatureCelsius >= 41f) {
                            DangerCoral
                        } else {
                            EmeraldMint
                        },
                        isHighlighted = uiState.scanPhase == ScanPhase.SCANNING_BATTERY,
                        onClick = onOpenBattery,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("square_card_battery")
                    )

                    SquareFeatureTile(
                        title = stringResource(R.string.tile_one_tap_scan),
                        metric = if (isScanning) {
                            "Scanning ${(uiState.scanProgress * 100).toInt()}%"
                        } else {
                            "Score $healthScore/100"
                        },
                        progress = if (isScanning) uiState.scanProgress else healthScore / 100f,
                        icon = Icons.Default.Radar,
                        accentColor = ProGold,
                        isHighlighted = isScanning,
                        spinRing = isScanning,
                        onClick = onRunOneTapScan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("square_card_one_tap_scan")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(visible = isScanning || uiState.scanPhase == ScanPhase.COMPLETED) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isScanning) CyanElectric.copy(alpha = 0.5f) else EmeraldMint.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isScanning) Icons.Default.Radar else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isScanning) CyanElectric else EmeraldMint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (uiState.scanPhase) {
                                        ScanPhase.SCANNING_CACHE -> "Scanning App Caches..."
                                        ScanPhase.SCANNING_RAM -> "Checking RAM Pressure..."
                                        ScanPhase.SCANNING_BATTERY -> "Testing Battery Sensors..."
                                        ScanPhase.SCANNING_STORAGE -> "Auditing Storage Health..."
                                        else -> "Scan Complete • ${uiState.scanSummary.findings.size} Insights"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!isScanning) {
                                TextButton(
                                    onClick = onOpenScanDetails,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Details")
                                }
                            }
                        }
                        if (isScanning) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { uiState.scanProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = CyanElectric,
                                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }

            // 1Tap Cleaner Style Main Dashboard Sections
            SectionHeader(
                title = "Cleaner & Device Tools",
                subtitle = "1Tap quick modules for apps, SD, defaults & reports",
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Recommended for You
            Card(
                onClick = if (largeCacheCount > 0) onOpenCacheCleaner else onOpenWeeklyReport,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("dashboard_recommended_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                ),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanElectric.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Recommend,
                            contentDescription = "Recommended for You",
                            tint = CyanElectric
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recommended for You",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                uiState.storage.totalReclaimableAppBytes > 0L ->
                                    "${formatBytes(uiState.storage.totalReclaimableAppBytes)} app sandbox cache ready to clean"
                                uiState.installedApps.any { it.isLargeApp } ->
                                    "${uiState.installedApps.count { it.isLargeApp }} large apps ready for Guided Cache Cleaning"
                                else -> "Check your Weekly Cleaning Report & AI Storage Audit"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2-Column 1Tap Cleaner Menu Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardModuleCard(
                        title = "Cache Cleaner",
                        subtitle = "${uiState.installedApps.size} apps ready",
                        icon = Icons.Default.CleaningServices,
                        accentColor = CyanElectric,
                        onClick = onOpenCacheCleaner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_cache_cleaner")
                    )
                    DashboardModuleCard(
                        title = "SD Cleaner",
                        subtitle = if (uiState.storage.sdCardMounted) formatBytes(uiState.storage.sdFreeBytes) else "Folder Scan",
                        icon = Icons.Default.SdCard,
                        accentColor = ProGold,
                        onClick = onOpenSdCleaner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_sd_cleaner")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardModuleCard(
                        title = "Defaults Cleaner",
                        subtitle = "${uiState.defaultHandlers.size} roles",
                        icon = Icons.Default.AppShortcut,
                        accentColor = EmeraldMint,
                        onClick = onOpenDefaultsCleaner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_defaults_cleaner")
                    )
                    DashboardModuleCard(
                        title = "App Groups",
                        subtitle = "By category",
                        icon = Icons.Default.Category,
                        accentColor = Color(0xFF4C9AFF),
                        onClick = onOpenAppGroups,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_app_groups")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardModuleCard(
                        title = "Upgrade to Full",
                        subtitle = if (uiState.preferences.proUnlocked) "Pro Active" else "Unlock AI & Pro",
                        icon = Icons.Default.WorkspacePremium,
                        accentColor = ProGold,
                        trailingBadge = "PRO",
                        onClick = onOpenUpgradePro,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_upgrade_pro")
                    )
                    DashboardModuleCard(
                        title = "Help",
                        subtitle = "Guides & FAQ",
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onOpenHelp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_help")
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SquareFeatureTile(
    title: String,
    metric: String,
    progress: Float,
    icon: ImageVector,
    accentColor: Color,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    spinRing: Boolean = false
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "square_progress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "tile_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )

    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ),
        border = BorderStroke(
            width = if (isHighlighted) 1.8.dp else 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (isHighlighted) 0.95f else 0.55f),
                    Color.White.copy(alpha = 0.14f)
                )
            )
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 10.dp else 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isHighlighted) 0.24f else 0.12f),
                            Color.Transparent
                        )
                    )
                )
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier.size(60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 4.dp.toPx()
                        val inset = strokePx / 2f + 2.dp.toPx()
                        val diameter = size.minDimension - inset * 2f
                        val topLeft = Offset(inset, inset)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = accentColor.copy(alpha = 0.18f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx)
                        )

                        if (spinRing) {
                            rotate(degrees = rotation) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(Color.Transparent, accentColor, Color.White)
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = 220f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                        } else {
                            drawArc(
                                brush = Brush.linearGradient(
                                    colors = listOf(accentColor, accentColor.copy(alpha = 0.65f))
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = metric,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DashboardModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingBadge != null) {
                ProBadge(text = trailingBadge)
            }
        }
    }
}
