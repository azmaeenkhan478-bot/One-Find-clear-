package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ai.GroundedSource
import com.example.ui.AiAssistantUiState
import com.example.ui.AiAttachment
import com.example.ui.AiMode
import com.example.ui.ChatMessage
import com.example.ui.DeviceUiState
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.WarningAmber

@Composable
fun AiDualAssistantSection(
    uiState: DeviceUiState,
    onSwitchAiMode: (AiMode) -> Unit,
    onToggleWebSearch: (Boolean) -> Unit,
    onToggleVoiceReplies: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onStopVoiceInput: () -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onAttachDocumentUri: (Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onClearChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = uiState.aiAssistantState is AiAssistantUiState.Loading ||
        uiState.aiAssistantState is AiAssistantUiState.Streaming
    val isOfflineMode = uiState.activeAiMode == AiMode.OFFLINE

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceInput()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImageUri(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAttachDocumentUri(uri)
        }
    }

    LaunchedEffect(
        uiState.activeAiMode,
        uiState.chatMessages.size,
        uiState.chatMessages.lastOrNull()?.text?.length
    ) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex)
        }
    }

    val quickPrompts = remember(isOfflineMode) {
        if (isOfflineMode) {
            listOf(
                "Who created One Find Clear?",
                "245 * 18 + sqrt(144)",
                "Translate to Bengali: Technology",
                "Check my phone info",
                "What should I study today?",
                "How does One Find Clear work?"
            )
        } else {
            listOf(
                "Run AI Phone Doctor diagnosis",
                "Give me a full Performance Report",
                "Smart cleaning recommendations",
                "Who created One Find Clear?",
                "How to improve my English fast?",
                "How does the internet work?"
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Two prominent Mode Switcher Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiModeSwitcherCard(
                title = "Offline AI",
                subtitle = "No Internet • Fast Local",
                icon = Icons.Default.Bolt,
                isSelected = isOfflineMode,
                accentColor = EmeraldMint,
                onClick = { onSwitchAiMode(AiMode.OFFLINE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_mode_offline_button")
            )
            AiModeSwitcherCard(
                title = "Online AI",
                subtitle = if (uiState.isNetworkConnected) "Gemini • Search • Vision" else "Internet Unavailable",
                icon = if (uiState.isNetworkConnected) Icons.Default.AutoAwesome else Icons.Default.CloudOff,
                isSelected = !isOfflineMode,
                accentColor = if (uiState.isNetworkConnected) CyanElectric else WarningAmber,
                onClick = { onSwitchAiMode(AiMode.ONLINE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_mode_online_button")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Active Mode Indicator & Toolbar Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val badgeColor = if (isOfflineMode) EmeraldMint else CyanElectric
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("active_ai_mode_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOfflineMode) "Active: Offline AI" else "Active: Online AI",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor
                    )
                }
            }

            if (!isOfflineMode) {
                FilterChip(
                    selected = uiState.onlineWebSearchEnabled,
                    onClick = { onToggleWebSearch(!uiState.onlineWebSearchEnabled) },
                    label = { Text("Web Search") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Toggle Web Search",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanElectric.copy(alpha = 0.18f),
                        selectedLabelColor = CyanElectric,
                        selectedLeadingIconColor = CyanElectric
                    )
                )
            }

            FilterChip(
                selected = uiState.isVoiceRepliesEnabled,
                onClick = onToggleVoiceReplies,
                label = { Text(if (uiState.isVoiceRepliesEnabled) "Voice On" else "Voice") },
                leadingIcon = {
                    Icon(
                        imageVector = if (uiState.isVoiceRepliesEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle Voice Replies",
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            Surface(
                onClick = { if (!isBusy) onClearChat() },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.testTag("clear_chat_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear Chat",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // No Internet Banner while Online Mode is Selected
        AnimatedVisibility(visible = !isOfflineMode && !uiState.isNetworkConnected) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = MaterialTheme.shapes.medium,
                color = WarningAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "No Internet",
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No internet connection. Switch to Offline AI to chat without internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { onSwitchAiMode(AiMode.OFFLINE) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldMint.copy(alpha = 0.22f),
                            contentColor = EmeraldMint
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("switch_offline_banner_button")
                    ) {
                        Text("Use Offline", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Message History
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(uiState.chatMessages, key = { "${it.mode.name}_${it.id}" }) { msg ->
                DualChatBubble(message = msg)
            }
        }

        // Voice Listening Indicator Banner
        AnimatedVisibility(visible = uiState.voiceState.isListening) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                color = EmeraldMint.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Listening",
                        tint = EmeraldMint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.voiceState.partialTranscript.ifBlank {
                            if (isOfflineMode) "Listening (Offline Voice)..." else "Listening..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldMint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Error Banner
        if (uiState.aiAssistantState is AiAssistantUiState.Error) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                color = DangerCoral.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, DangerCoral.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "AI Error",
                        tint = DangerCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.aiAssistantState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerCoral,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Prompts Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { if (!isBusy) onSendMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.bodySmall) }
                )
            }
        }

        // Pending Multimodal Attachment Preview Pill (Online Mode)
        val pendingAttachment = if (!isOfflineMode) uiState.pendingAttachment else null
        if (pendingAttachment != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                shape = MaterialTheme.shapes.small,
                color = CyanElectric.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (pendingAttachment is AiAttachment.ImageAttachment) {
                            Icons.Default.Image
                        } else {
                            Icons.Default.Description
                        },
                        contentDescription = null,
                        tint = CyanElectric,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Attached: ${pendingAttachment.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanElectric,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearAttachment,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove Attachment",
                            tint = CyanElectric,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Composer Row: Multimodal Attachments + Voice Mic + Text Input + Send
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isOfflineMode) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("ai_attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Attach Image",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        documentPickerLauncher.launch(arrayOf("application/pdf", "text/*"))
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("ai_attach_doc_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Attach PDF or Document",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = {
                    if (uiState.voiceState.isListening) {
                        onStopVoiceInput()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            onStartVoiceInput()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("ai_voice_input_button"),
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (uiState.voiceState.isListening) DangerCoral else EmeraldMint
                )
            ) {
                Icon(
                    imageVector = if (uiState.voiceState.isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (uiState.voiceState.isListening) "Stop Listening" else "Voice Input"
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                placeholder = {
                    Text(
                        text = if (isOfflineMode) "Ask Offline AI..." else "Ask Online AI...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                shape = MaterialTheme.shapes.large,
                maxLines = 3,
                enabled = !isBusy
            )

            Spacer(modifier = Modifier.width(6.dp))

            val canSend = !isBusy && (inputText.isNotBlank() || pendingAttachment != null)
            IconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    onSendMessage(toSend)
                },
                enabled = canSend,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ai_chat_send_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isOfflineMode) EmeraldMint else MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Message"
                    )
                }
            }
        }
    }
}

@Composable
private fun AiModeSwitcherCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        animationSpec = tween(240),
        label = "mode_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        animationSpec = tween(240),
        label = "mode_card_border"
    )

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isSelected) 0.25f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DualChatBubble(message: ChatMessage) {
    val uriHandler = LocalUriHandler.current
    val modeColor = if (message.mode == AiMode.OFFLINE) EmeraldMint else CyanElectric

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) {
                if (message.mode == AiMode.OFFLINE) Color(0xFF0E6E52) else MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
            },
            border = if (message.isUser) {
                null
            } else {
                BorderStroke(1.dp, modeColor.copy(alpha = 0.35f))
            }
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (message.mode == AiMode.OFFLINE) Icons.Default.Bolt else Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = modeColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (message.mode == AiMode.OFFLINE) "Offline AI" else "Online AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = modeColor
                        )
                    }
                }

                if (!message.attachmentLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = "Attachment: ${message.attachmentLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (message.isStreaming && message.text.isBlank()) {
                    AiThinkingDotsIndicator(
                        label = if (message.mode == AiMode.OFFLINE) "Thinking locally..." else "Thinking & analyzing...",
                        dotColor = modeColor
                    )
                } else {
                    val displayedText = if (message.isStreaming) "${message.text} ▍" else message.text
                    Text(
                        text = displayedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (message.isUser) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (!message.isStreaming && message.sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Verified Sources",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { source ->
                            SourceChip(
                                source = source,
                                onClick = {
                                    runCatching { uriHandler.openUri(source.uri) }
                                }
                            )
                        }
                    }
                }

                if (!message.isStreaming && !message.searchSuggestionsHtml.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    GoogleSearchSuggestionsChipBar(
                        renderedHtml = message.searchSuggestionsHtml,
                        onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiThinkingDotsIndicator(
    label: String,
    dotColor: Color
) {
    val transition = rememberInfiniteTransition(label = "ai_thinking")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dot3"
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        listOf(dot1, dot2, dot3).forEach { alphaVal ->
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(7.dp)
                    .alpha(alphaVal)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SourceChip(
    source: GroundedSource,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = CyanElectric.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = source.title,
                style = MaterialTheme.typography.labelSmall,
                color = CyanElectric,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "Open source",
                tint = CyanElectric,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GoogleSearchSuggestionsChipBar(
    renderedHtml: String,
    onOpenUrl: (String) -> Unit
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.javaScriptEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            onOpenUrl(url)
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, renderedHtml, "text/html", "UTF-8", null)
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    )
}
