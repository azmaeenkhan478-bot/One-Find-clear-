package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.formatBytes
import com.example.ui.DeviceUiState
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.WarningAmber

@Composable
fun JunkCleanerTabContent(
    uiState: DeviceUiState,
    onToggleCategory: (String) -> Unit,
    onCleanJunk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedBytes = remember(uiState.cacheCategories) {
        uiState.cacheCategories.filter { it.isSelected }.sumOf { it.bytes }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Junk Cleaner", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Scan & purge temporary app buffers, shader caches, and diagnostic logs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!uiState.lastCleanupMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = EmeraldMint.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = uiState.lastCleanupMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldMint,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        items(uiState.cacheCategories, key = { it.id }) { cat ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleCategory(cat.id) },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = cat.isSelected,
                        onCheckedChange = { onToggleCategory(cat.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${cat.subtitle} • ${cat.fileCount} item(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        formatBytes(cat.bytes),
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanElectric
                    )
                }
            }
        }

        item {
            Button(
                onClick = onCleanJunk,
                enabled = !uiState.isCleaning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("toolbox_clean_junk_button")
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clean Junk (${formatBytes(selectedBytes)})")
            }
        }
    }
}

@Composable
fun DuplicateFinderTabContent(
    uiState: DeviceUiState,
    onScanFolder: (Uri) -> Unit,
    onDeleteUris: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) onScanFolder(uri)
    }

    var pendingDeleteUri by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Duplicate File Finder", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Compares real SHA-256 content hashes inside any folder you choose.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { folderPicker.launch(null) },
                        enabled = !uiState.isFindingDuplicates,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (uiState.isFindingDuplicates) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (uiState.safFolderName == null) "Pick Folder to Find Duplicates" else "Scan Another Folder")
                    }
                }
            }
        }

        if (uiState.duplicateGroups.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (uiState.safFolderName == null) {
                            "Choose a folder (e.g., Downloads) to detect exact duplicate files."
                        } else {
                            "No duplicate files found in ${uiState.safFolderName}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.duplicateGroups, key = { it.sha256 }) { group ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                    ),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${group.files.size} Identical Copies", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Wasted ${formatBytes(group.wastedBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarningAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        group.files.forEachIndexed { idx, file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (idx == 0) "Original • ${formatBytes(file.sizeBytes)}" else "Duplicate • ${formatBytes(file.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (idx > 0) {
                                    IconButton(
                                        onClick = { pendingDeleteUri = file.uriString to file.name }
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete duplicate ${file.name}",
                                            tint = WarningAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteUri?.let { (uri, name) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUri = null },
            title = { Text("Delete Duplicate File?") },
            text = { Text("Permanently remove '$name'? Your original copy will remain.") },
            confirmButton = {
                Button(onClick = {
                    pendingDeleteUri = null
                    onDeleteUris(listOf(uri), "Duplicate File Removal")
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUri = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun LargeFilesTabContent(
    uiState: DeviceUiState,
    onScanFolder: (Uri) -> Unit,
    onToggleSafFile: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) onScanFolder(uri)
    }

    var showConfirm by remember { mutableStateOf(false) }
    val largeFiles = remember(uiState.safScannedFiles) {
        uiState.safScannedFiles.filter { it.isLargeFile }
    }
    val selectedCount = remember(largeFiles) { largeFiles.count { it.isSelected } }
    val selectedBytes = remember(largeFiles) { largeFiles.filter { it.isSelected }.sumOf { it.sizeBytes } }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Large File Finder (>= 5 MB)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Inspect oversized videos, installers, or archives in any chosen folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { folderPicker.launch(null) },
                        enabled = !uiState.isScanningSaf,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Folder to Scan")
                    }
                    if (selectedCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete $selectedCount Selected (${formatBytes(selectedBytes)})")
                        }
                    }
                }
            }
        }

        items(largeFiles, key = { it.uriString }) { file ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSafFile(file.uriString) },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = file.isSelected, onCheckedChange = { onToggleSafFile(file.uriString) })
                    Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = WarningAmber)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(file.mimeType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatBytes(file.sizeBytes), style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Delete $selectedCount Large File(s)?") },
            text = { Text("Free ${formatBytes(selectedBytes)} permanently? This cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    showConfirm = false
                    onDeleteSelected()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PhotoCleanerTabContent(
    uiState: DeviceUiState,
    onScanFolder: (Uri) -> Unit,
    onInspectPickedPhotos: (List<Uri>) -> Unit,
    onDeleteSafPhotos: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) onScanFolder(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) onInspectPickedPhotos(uris)
    }

    var pendingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Photo Cleaner", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Inspect oversized photos using zero-permission Photo Picker or scan a Pictures folder via SAF to clean directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan Folder")
                        }
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo Picker")
                        }
                    }
                }
            }
        }

        items(uiState.photoEntries, key = { it.uriString }) { photo ->
            val canDeleteDirectly = photo.uriString.contains("/tree/")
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
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = if (photo.isLargePhoto) WarningAmber else CyanElectric
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(photo.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val dims = if (photo.width > 0 && photo.height > 0) "${photo.width}x${photo.height} • " else ""
                        Text(
                            text = "$dims${formatBytes(photo.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (photo.isLargePhoto) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canDeleteDirectly) {
                        IconButton(onClick = { pendingPhoto = photo.uriString to photo.name }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${photo.name}", tint = WarningAmber)
                        }
                    }
                }
            }
        }
    }

    pendingPhoto?.let { (uri, name) ->
        AlertDialog(
            onDismissRequest = { pendingPhoto = null },
            title = { Text("Delete Photo?") },
            text = { Text("Permanently remove '$name' from this folder?") },
            confirmButton = {
                Button(onClick = {
                    pendingPhoto = null
                    onDeleteSafPhotos(listOf(uri), "Photo Cleaner")
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhoto = null }) { Text("Cancel") }
            }
        )
    }
}
