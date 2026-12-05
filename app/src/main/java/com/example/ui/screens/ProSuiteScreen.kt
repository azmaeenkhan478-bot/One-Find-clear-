package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.formatBytes
import com.example.ui.AiMode
import com.example.ui.DeviceUiState
import com.example.ui.StorageAuditUiState
import com.example.ui.components.ProBadge
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ProGold
import com.example.ui.theme.WarningAmber

enum class ProSubTab {
    ASSISTANT,
    STORAGE_REPORT,
    UPGRADE
}

@Composable
fun ProSuiteScreen(
    uiState: DeviceUiState,
    selectedSubTab: ProSubTab,
    onSelectSubTab: (ProSubTab) -> Unit,
    onSwitchAiMode: (AiMode) -> Unit,
    onToggleWebSearch: (Boolean) -> Unit,
    onToggleVoiceReplies: () -> Unit,
    onCreateVoiceInputIntent: () -> Intent,
    onVoiceInputError: (String) -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onAttachDocumentUri: (Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onClearChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onGenerateStorageAudit: () -> Unit,
    onNavigateToDeepCleaner: () -> Unit,
    onToggleProUnlocked: (Boolean) -> Unit,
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
            Card(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.pro_ai_banner_1796390507752),
                        contentDescription = "One Find Clear Pro AI Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE6070D19),
                                        Color(0x99070D19),
                                        Color(0x40070D19)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.align(Alignment.CenterStart)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "One Find Clear AI",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                ProBadge(text = if (uiState.preferences.proUnlocked) "FULL PRO" else "PREVIEW")
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Dual Offline & Online AI • Phone Doctor • Health Audit",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E4FF)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_subtab_selector")
            ) {
                SegmentedButton(
                    selected = selectedSubTab == ProSubTab.ASSISTANT,
                    onClick = { onSelectSubTab(ProSubTab.ASSISTANT) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    icon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                ) { Text("AI Chat") }
                SegmentedButton(
                    selected = selectedSubTab == ProSubTab.STORAGE_REPORT,
                    onClick = { onSelectSubTab(ProSubTab.STORAGE_REPORT) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    icon = {
                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                ) { Text("Health Audit") }
                SegmentedButton(
                    selected = selectedSubTab == ProSubTab.UPGRADE,
                    onClick = { onSelectSubTab(ProSubTab.UPGRADE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    icon = {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                ) { Text("Full Pro") }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedSubTab) {
                ProSubTab.ASSISTANT -> AiDualAssistantSection(
                    uiState = uiState,
                    onSwitchAiMode = onSwitchAiMode,
                    onToggleWebSearch = onToggleWebSearch,
                    onToggleVoiceReplies = onToggleVoiceReplies,
                    onCreateVoiceInputIntent = onCreateVoiceInputIntent,
                    onVoiceInputError = onVoiceInputError,
                    onAttachImageUri = onAttachImageUri,
                    onAttachDocumentUri = onAttachDocumentUri,
                    onClearAttachment = onClearAttachment,
                    onClearChat = onClearChat,
                    onSendMessage = onSendMessage,
                    modifier = Modifier.weight(1f)
                )
                ProSubTab.STORAGE_REPORT -> StorageHealthReportContent(
                    uiState = uiState,
                    onGenerateAudit = onGenerateStorageAudit,
                    onNavigateToDeepCleaner = onNavigateToDeepCleaner,
                    modifier = Modifier.weight(1f)
                )
                ProSubTab.UPGRADE -> UpgradeFullVersionContent(
                    proUnlocked = uiState.preferences.proUnlocked,
                    onToggleProUnlocked = onToggleProUnlocked,
                    onOpenAiChat = { onSelectSubTab(ProSubTab.ASSISTANT) },
                    onOpenHealthAudit = { onSelectSubTab(ProSubTab.STORAGE_REPORT) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun UpgradeFullVersionContent(
    proUnlocked: Boolean,
    onToggleProUnlocked: (Boolean) -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenHealthAudit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val proBenefits = listOf(
        "AI Smart Assistant" to "Live streaming Gemini assistant aware of your storage, RAM & battery sensors.",
        "Storage Health Report" to "Structured AI storage wear & bottleneck audit with prioritized cleanup steps.",
        "Fast Guided Clean Mode" to "Guided step-by-step cache queue pacing & Weekly Cleaning Report history.",
        "Zero-Ad Clean Experience" to "Clean, distraction-free Pro dashboard with full diagnostic visibility."
    )

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                ),
                border = BorderStroke(1.dp, ProGold.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Upgrade to Full Version", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (proUnlocked) "Full Pro Suite is Active" else "Enable Full Pro Access",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (proUnlocked) EmeraldMint else ProGold
                            )
                        }
                        Switch(
                            checked = proUnlocked,
                            onCheckedChange = onToggleProUnlocked
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenAiChat, modifier = Modifier.weight(1f)) {
                            Text("Open AI Chat")
                        }
                        Button(onClick = onOpenHealthAudit, modifier = Modifier.weight(1f)) {
                            Text("Health Report")
                        }
                    }
                }
            }
        }

        items(proBenefits) { (title, desc) ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ProGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageHealthReportContent(
    uiState: DeviceUiState,
    onGenerateAudit: () -> Unit,
    onNavigateToDeepCleaner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val storage = uiState.storage
    val auditState = uiState.storageAuditState

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SdStorage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.storage_health_report_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        ProBadge(text = storage.pressureLabel.uppercase())
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { (storage.usedPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (storage.usedPercent >= 85f) WarningAmber else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    StorageBreakdownLine("Total Internal Capacity", formatBytes(storage.totalBytes))
                    StorageBreakdownLine("Used Storage (${storage.usedPercent.toInt()}%)", formatBytes(storage.usedBytes))
                    StorageBreakdownLine("Available Free Space", formatBytes(storage.freeBytes))
                    StorageBreakdownLine("App & Code Cache Footprint", formatBytes(storage.totalReclaimableAppBytes))
                    if (storage.allocatableBytes > 0L) {
                        StorageBreakdownLine("System Allocatable Quota", formatBytes(storage.allocatableBytes))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onGenerateAudit,
                        enabled = auditState !is StorageAuditUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_storage_audit_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (auditState is StorageAuditUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating AI Storage Audit...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate AI Storage Health Audit")
                        }
                    }
                }
            }
        }

        when (auditState) {
            is StorageAuditUiState.Idle -> {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Run an AI-Powered Storage Health Audit",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Gemini analyzes your live free-space headroom, flash wear pressure, and cache footprint to produce a personalized health grade and cleanup plan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            is StorageAuditUiState.Loading -> Unit
            is StorageAuditUiState.Error -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = DangerCoral.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, DangerCoral.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = DangerCoral)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = auditState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DangerCoral
                            )
                        }
                    }
                }
            }
            is StorageAuditUiState.Success -> {
                val report = auditState.report
                val gradeColor = when (report.healthGrade) {
                    "A", "B" -> EmeraldMint
                    "C" -> WarningAmber
                    else -> DangerCoral
                }
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(gradeColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = report.healthGrade,
                                            style = MaterialTheme.typography.displayMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = gradeColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "AI Storage Health Grade",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Flash Wear Risk: ${report.wearRiskLevel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = gradeColor
                                        )
                                    }
                                }
                                Icon(Icons.Default.Shield, contentDescription = null, tint = gradeColor)
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = report.overallSummary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (report.bottlenecks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text("Detected Bottlenecks", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                report.bottlenecks.forEach { bottleneck ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.WarningAmber,
                                            contentDescription = null,
                                            tint = WarningAmber,
                                            modifier = Modifier.padding(top = 2.dp).size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = bottleneck,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (report.actionPlan.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text("Prioritized Cleanup Plan", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                report.actionPlan.forEach { step ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldMint,
                                            modifier = Modifier.padding(top = 2.dp).size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = step,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                onClick = onNavigateToDeepCleaner,
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Open Large File & Junk Toolbox", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Inspect duplicates, large files & junk safely",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ProBadge(text = "OPEN")
                }
            }
        }
    }
}

@Composable
private fun StorageBreakdownLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
