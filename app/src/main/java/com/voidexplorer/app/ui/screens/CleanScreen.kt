package com.voidexplorer.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.local.db.FolderRollupEntity
import com.voidexplorer.app.domain.clean.DuplicateGroup
import com.voidexplorer.app.domain.clean.DuplicateScanProgress
import com.voidexplorer.app.ui.components.VoidConfirmDialog
import com.voidexplorer.app.ui.components.VoidEmptyState
import com.voidexplorer.app.ui.components.VoidFileRow
import com.voidexplorer.app.ui.components.VoidFolderTile
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular

data class CleanUiState(
    val hasScan: Boolean = false,
    val largeFiles: List<VoidFileNode> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val duplicateProgress: DuplicateScanProgress? = null,
    val isFindingDuplicates: Boolean = false,
    val emptyFolders: List<FolderRollupEntity> = emptyList(),
    val oldDownloads: List<VoidFileNode> = emptyList(),
    val apkFiles: List<VoidFileNode> = emptyList(),
    val selectedUris: Set<String> = emptySet(),
    val largeThresholdBytes: Long = 100L * 1024L * 1024L,
    val oldDownloadDays: Int = 60
)

@Composable
fun CleanScreen(
    state: CleanUiState,
    onStartScan: () -> Unit,
    onRunDuplicateFinder: () -> Unit,
    onChangeLargeThreshold: (Long) -> Unit,
    onToggleSelectUri: (String) -> Unit,
    onClearSelection: () -> Unit,
    onExecuteDelete: (preferVoidBin: Boolean) -> Unit,
    onOpenFile: (VoidFileNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    var section by remember { mutableStateOf(0) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    val allCandidateFiles = remember(state) {
        buildMap {
            state.largeFiles.forEach { put(it.uri, it) }
            state.duplicateGroups.flatMap { it.files }.forEach { put(it.uri, it) }
            state.oldDownloads.forEach { put(it.uri, it) }
            state.apkFiles.forEach { put(it.uri, it) }
        }
    }
    val selectedNodes = state.selectedUris.mapNotNull { allCandidateFiles[it] }
    val selectedTotalBytes = selectedNodes.sumOf { it.sizeBytes }

    if (!state.hasScan) {
        VoidEmptyState(
            icon = Icons.Rounded.CleaningServices,
            title = "Scan First for Safe Discovery",
            description = "VOID never deletes anything automatically. Run a storage scan to discover large files, duplicates, empty folders, old downloads, and APK installers.",
            actionLabel = "Scan Now",
            onAction = onStartScan,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Section filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Large (${state.largeFiles.size})",
                "Duplicates (${state.duplicateGroups.size})",
                "Empty (${state.emptyFolders.size})",
                "Old Downloads (${state.oldDownloads.size})",
                "APKs (${state.apkFiles.size})"
            ).forEachIndexed { idx, label ->
                val active = section == idx
                Surface(
                    color = if (active) palette.accent else palette.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                    modifier = Modifier.clickable { section = idx }
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = if (active) palette.onAccent else palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (section) {
                0 -> {
                    item(key = "threshold_chips") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(50L, 100L, 500L, 1024L).forEach { mb ->
                                val bytes = mb * 1024L * 1024L
                                val active = state.largeThresholdBytes == bytes
                                Surface(
                                    color = if (active) palette.accent.copy(alpha = 0.16f) else palette.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                                    modifier = Modifier.clickable { onChangeLargeThreshold(bytes) }
                                ) {
                                    Text(
                                        if (mb >= 1024L) "≥ 1 GB" else "≥ $mb MB",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = if (active) palette.accent else palette.secondaryText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    items(state.largeFiles, key = { "cl_${it.id}" }) { node ->
                        SelectableCleanRow(
                            node = node,
                            checked = node.uri in state.selectedUris,
                            onToggle = { onToggleSelectUri(node.uri) },
                            onClick = { onOpenFile(node) }
                        )
                    }
                }

                1 -> {
                    item(key = "dup_header") {
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("3-Stage Duplicate Verification", style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                Text(
                                    "1) Exact size → 2) Partial 64KB+64KB SHA-256 → 3) Full streaming SHA-256. You always choose which copies to remove.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.tertiaryText
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                if (state.isFindingDuplicates && state.duplicateProgress != null) {
                                    val p = state.duplicateProgress
                                    Text(
                                        "Stage ${p.stage}/3: ${p.stageLabel} (${p.processed}/${p.total})",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = palette.accent
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { if (p.total > 0) p.processed.toFloat() / p.total else 0f },
                                        color = palette.accent,
                                        trackColor = palette.border,
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                } else {
                                    Button(
                                        onClick = onRunDuplicateFinder,
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                                    ) {
                                        Text(if (state.duplicateGroups.isEmpty()) "Find Verified Duplicates" else "Re-run Verification")
                                    }
                                }
                            }
                        }
                    }
                    items(state.duplicateGroups, key = { "dup_${it.sha256}" }) { group ->
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "${group.files.size} identical files · ${FileSizeFormatter.formatBytes(group.sizeBytes)} each",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    color = palette.accent
                                )
                                Text(
                                    "SHA-256: ${group.sha256.take(16)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.tertiaryText
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                group.files.forEach { file ->
                                    SelectableCleanRow(
                                        node = file,
                                        checked = file.uri in state.selectedUris,
                                        onToggle = { onToggleSelectUri(file.uri) },
                                        onClick = { onOpenFile(file) }
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (state.emptyFolders.isEmpty()) {
                        item(key = "no_empty") {
                            Text("No empty folders detected in latest scan.", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
                        }
                    }
                    items(state.emptyFolders, key = { "ef_${it.folderUri}" }) { folder ->
                        VoidFolderTile(
                            title = folder.folderName.ifBlank { "Empty Folder" },
                            subtitle = "0 files inside",
                            sizeLabel = "0 B",
                            onClick = {}
                        )
                    }
                }

                3 -> {
                    item(key = "old_dl_note") {
                        Text(
                            "Downloaded over ${state.oldDownloadDays} days ago.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.tertiaryText
                        )
                    }
                    items(state.oldDownloads, key = { "od_${it.id}" }) { node ->
                        SelectableCleanRow(
                            node = node,
                            checked = node.uri in state.selectedUris,
                            onToggle = { onToggleSelectUri(node.uri) },
                            onClick = { onOpenFile(node) }
                        )
                    }
                }

                4 -> {
                    items(state.apkFiles, key = { "apk_${it.id}" }) { node ->
                        SelectableCleanRow(
                            node = node,
                            checked = node.uri in state.selectedUris,
                            onToggle = { onToggleSelectUri(node.uri) },
                            onClick = { onOpenFile(node) }
                        )
                    }
                }
            }
            item(key = "clean_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Mandatory Review-First bottom bar
        if (selectedNodes.isNotEmpty()) {
            Surface(
                color = palette.elevatedSurface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${selectedNodes.size} selected · ${FileSizeFormatter.formatBytes(selectedTotalBytes)}",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = palette.primaryText
                        )
                        Text("Review before any removal", style = MaterialTheme.typography.labelSmall, color = palette.tertiaryText)
                    }
                    OutlinedButton(
                        onClick = onClearSelection,
                        border = BorderStroke(1.dp, palette.border)
                    ) { Text("Clear", color = palette.secondaryText) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showReviewSheet = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                    ) { Text("Review") }
                }
            }
        }
    }

    if (showReviewSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showReviewSheet = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Cleanup Review", color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${selectedNodes.size} item(s) · Reclaimable: ${FileSizeFormatter.formatBytes(selectedTotalBytes)}",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = palette.accent
                    )
                    selectedNodes.take(8).forEach { node ->
                        Text(
                            "• ${node.displayName} (${FileSizeFormatter.formatBytes(node.sizeBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            maxLines = 1
                        )
                    }
                    if (selectedNodes.size > 8) {
                        Text("…and ${selectedNodes.size - 8} more", style = MaterialTheme.typography.labelSmall, color = palette.tertiaryText)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showReviewSheet = false
                        onExecuteDelete(true)
                    }) { Text("VOID Bin", color = palette.accent) }
                    Button(
                        onClick = {
                            showReviewSheet = false
                            showConfirmDelete = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.danger)
                    ) { Text("Delete") }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showReviewSheet = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    if (showConfirmDelete) {
        VoidConfirmDialog(
            title = "Confirm Permanent Removal",
            message = "Remove ${selectedNodes.size} selected file(s) totaling ${FileSizeFormatter.formatBytes(selectedTotalBytes)}? This action cannot be undone.",
            confirmLabel = "Remove Now",
            destructive = true,
            onConfirm = {
                showConfirmDelete = false
                onExecuteDelete(false)
            },
            onDismiss = { showConfirmDelete = false }
        )
    }
}

@Composable
private fun SelectableCleanRow(
    node: VoidFileNode,
    checked: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
        border = BorderStroke(1.dp, if (checked) palette.accent else palette.border)
    ) {
        VoidFileRow(
            node = node,
            compact = true,
            selected = checked,
            onClick = onClick,
            trailing = {
                Checkbox(checked = checked, onCheckedChange = { onToggle() })
            }
        )
    }
}
