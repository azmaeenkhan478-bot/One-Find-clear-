package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.feedback.FeedbackAuthHelper
import com.example.feedback.FeedbackCategory
import com.example.feedback.FeedbackEntry
import com.example.feedback.FeedbackListUiState
import com.example.feedback.FeedbackRepository
import com.example.feedback.FeedbackStatus
import com.example.feedback.FeedbackSubmitUiState
import com.example.feedback.FeedbackViewModel
import com.example.feedback.authStateFlow
import com.example.feedback.formatFeedbackTimestamp
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ProGold
import com.example.ui.theme.WarningAmber
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun FeedbackSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val repository = remember(context) { FeedbackRepository(context.applicationContext) }
    val currentUser by remember(auth) { auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var authError by rememberSaveable { mutableStateOf<String?>(null) }
    var isSigningIn by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        FeedbackAuthHelper.attemptAutoSignIn(context, auth)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("feedback_section_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Feedback",
            subtitle = "Send feedback or bug reports securely to One Find Clear"
        )

        if (currentUser == null) {
            SignedOutFeedbackCard(
                isSigningIn = isSigningIn,
                authError = authError,
                onSignInClicked = {
                    if (!isSigningIn) {
                        scope.launch {
                            isSigningIn = true
                            authError = null
                            val result = FeedbackAuthHelper.onGoogleSignInClicked(context, auth)
                            isSigningIn = false
                            result.onFailure { err ->
                                authError = err.localizedMessage ?: "Google Sign-In failed."
                            }
                        }
                    }
                }
            )
        } else {
            val activeUser = currentUser!!
            key(activeUser.uid) {
                val isDeveloper = remember(activeUser.uid, activeUser.email, activeUser.isEmailVerified) {
                    repository.isDeveloperUser(activeUser)
                }
                val feedbackViewModel: FeedbackViewModel = viewModel(
                    key = activeUser.uid,
                    factory = viewModelFactory {
                        initializer {
                            FeedbackViewModel(
                                repository = repository,
                                currentUserId = activeUser.uid,
                                isDeveloper = isDeveloper
                            )
                        }
                    }
                )
                AuthenticatedFeedbackContent(
                    user = activeUser,
                    viewModel = feedbackViewModel,
                    onSignOut = {
                        scope.launch {
                            FeedbackAuthHelper.signOut(context, auth)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SignedOutFeedbackCard(
    isSigningIn: Boolean,
    authError: String?,
    onSignInClicked: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Feedback,
                    contentDescription = "Feedback Sign-In",
                    tint = CyanElectric,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sign in to Submit Feedback",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sign in with Google so submissions save securely to our online database. Developer Azmain Khan can also sign in here to open the private Developer Feedback Dashboard.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!authError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = DangerCoral.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerCoral,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onSignInClicked,
                enabled = !isSigningIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("google_sign_in_feedback_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isSigningIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Login,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSigningIn) "Signing in..." else "Sign in with Google")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthenticatedFeedbackContent(
    user: FirebaseUser,
    viewModel: FeedbackViewModel,
    onSignOut: () -> Unit
) {
    val listState by viewModel.feedbackListState.collectAsStateWithLifecycle()
    val submitState by viewModel.submitState.collectAsStateWithLifecycle()
    val triageError by viewModel.triageError.collectAsStateWithLifecycle()

    var selectedCategory by rememberSaveable { mutableStateOf(FeedbackCategory.SUGGESTIONS) }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var messageInput by rememberSaveable { mutableStateOf("") }
    var dashboardFilter by rememberSaveable { mutableStateOf<FeedbackCategory?>(null) }

    LaunchedEffect(submitState) {
        if (submitState is FeedbackSubmitUiState.Confirmed) {
            messageInput = ""
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (viewModel.isDeveloper) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Verified Developer",
                                tint = ProGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Creator Dashboard Unlocked (Azmain Khan)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ProGold
                            )
                        }
                    } else {
                        Text(
                            text = user.email.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("feedback_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FeedbackCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("feedback_category_${category.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 80) nameInput = it },
                label = { Text("Name (Optional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("feedback_name_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = emailInput,
                onValueChange = { if (it.length <= 120) emailInput = it },
                label = { Text("Email (Optional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("feedback_email_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = messageInput,
                onValueChange = { if (it.length <= 2000) messageInput = it },
                label = { Text("Your Feedback *") },
                placeholder = { Text("Describe a bug, request a feature, or share a suggestion...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("feedback_message_input")
            )

            Spacer(modifier = Modifier.height(12.dp))
            val isSubmitting = submitState is FeedbackSubmitUiState.Submitting
            Button(
                onClick = {
                    viewModel.submitFeedback(
                        name = nameInput,
                        email = emailInput,
                        category = selectedCategory,
                        message = messageInput
                    )
                },
                enabled = !isSubmitting && messageInput.trim().length >= 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_feedback_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSubmitting) "Submitting..." else "Submit Feedback")
            }

            AnimatedVisibility(visible = submitState is FeedbackSubmitUiState.Confirmed || submitState is FeedbackSubmitUiState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                when (val s = submitState) {
                    is FeedbackSubmitUiState.Confirmed -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("feedback_confirmation_banner"),
                            shape = MaterialTheme.shapes.medium,
                            color = EmeraldMint.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Feedback Submitted",
                                    tint = EmeraldMint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Thank you! Feedback submitted.",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldMint
                                    )
                                    Text(
                                        text = "${FeedbackCategory.fromRaw(s.entry.category).label} • ${s.formattedDateTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    is FeedbackSubmitUiState.Error -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = DangerCoral.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerCoral,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (viewModel.isDeveloper) "developer_feedback_dashboard" else "my_feedback_history"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (viewModel.isDeveloper) ProGold.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (viewModel.isDeveloper) {
                            "Developer Feedback Dashboard"
                        } else {
                            "Your Submitted Feedback"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (viewModel.isDeveloper) {
                            "Authorized view for Azmain Khan • Live submissions"
                        } else {
                            "Only your own feedback entries are visible here"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (viewModel.isDeveloper) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = dashboardFilter == null,
                        onClick = { dashboardFilter = null },
                        label = { Text("All") }
                    )
                    FeedbackCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = dashboardFilter == cat,
                            onClick = { dashboardFilter = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (!triageError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = triageError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerCoral
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            when (val state = listState) {
                FeedbackListUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                is FeedbackListUiState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerCoral
                    )
                }
                is FeedbackListUiState.Success -> {
                    val displayed = state.items.filter { entry ->
                        dashboardFilter == null || FeedbackCategory.fromRaw(entry.category) == dashboardFilter
                    }
                    if (displayed.isEmpty()) {
                        Text(
                            text = "No feedback entries yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        displayed.forEachIndexed { idx, entry ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                            FeedbackEntryRow(
                                entry = entry,
                                isDeveloper = viewModel.isDeveloper,
                                onUpdateStatus = { status -> viewModel.updateStatus(entry.id, status) },
                                onDelete = { viewModel.deleteFeedback(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackEntryRow(
    entry: FeedbackEntry,
    isDeveloper: Boolean,
    onUpdateStatus: (FeedbackStatus) -> Unit,
    onDelete: () -> Unit
) {
    val category = FeedbackCategory.fromRaw(entry.category)
    val status = FeedbackStatus.fromRaw(entry.status)
    val statusColor = when (status) {
        FeedbackStatus.OPEN -> WarningAmber
        FeedbackStatus.REVIEWED -> CyanElectric
        FeedbackStatus.RESOLVED -> EmeraldMint
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CyanElectric.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanElectric,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_feedback_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete feedback",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))

        val senderLine = buildString {
            append(entry.name.ifBlank { "Anonymous User" })
            if (entry.email.isNotBlank()) append(" (${entry.email})")
            if (entry.deviceModel.isNotBlank()) append(" • ${entry.deviceModel}")
        }
        Text(
            text = senderLine,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatFeedbackTimestamp(entry.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        )

        if (isDeveloper) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status != FeedbackStatus.REVIEWED) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(FeedbackStatus.REVIEWED) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mark_reviewed_${entry.id}")
                    ) {
                        Text("Mark Reviewed")
                    }
                }
                if (status != FeedbackStatus.RESOLVED) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(FeedbackStatus.RESOLVED) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("resolve_feedback_${entry.id}")
                    ) {
                        Text("Resolve")
                    }
                }
            }
        }
    }
}
