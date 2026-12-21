package com.voidexplorer.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.local.db.FolderRollupEntity
import com.voidexplorer.app.data.local.db.ScanSnapshotEntity
import com.voidexplorer.app.domain.treemap.TreemapInput
import com.voidexplorer.app.ui.components.VoidEmptyState
import com.voidexplorer.app.ui.components.VoidFileRow
import com.voidexplorer.app.ui.components.VoidFolderTile
import com.voidexplorer.app.ui.components.VoidTreemapCanvas
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular

data class CategoryBreakdownItem(
    val label: String,
    val bytes: Long,
    val count: Int,
    val fraction: Float
)

data class VisionUiState(
    val latestSnapshot: ScanSnapshotEntity? = null,
    val snapshots: List<ScanSnapshotEntity> = emptyList(),
    val largestFolders: List<FolderRollupEntity> = emptyList(),
    val largestFiles: List<VoidFileNode> = emptyList(),
    val coldFolders: List<FolderRollupEntity> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val treemapItems: List<TreemapInput> = emptyList()
)

@Composable
fun VisionScreen(
    state: VisionUiState,
    onStartScan: () -> Unit,
    onOpenFolder: (String, String) -> Unit,
    onOpenFile: (VoidFileNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    var selectedSection by remember { mutableStateOf(0) }
    val tabs = listOf("Treemap", "Folders", "Files", "Cold", "History")

    if (state.latestSnapshot == null) {
        VoidEmptyState(
            icon = Icons.Rounded.Radar,
            title = "No Storage Snapshot Yet",
            description = "Run a scan to generate an interactive squarified treemap, folder rankings, category breakdown, and snapshot diffs.",
            actionLabel = "Scan Now",
            onAction = onStartScan,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section switch pills
        item(key = "vision_tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = selectedSection == idx
                    Surface(
                        color = if (active) palette.accent else palette.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                        modifier = Modifier.weight(1f).clickable { selectedSection = idx }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) palette.onAccent else palette.secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item(key = "treemap_card") {
                    Text(
                        "STORAGE TREEMAP · ${FileSizeFormatter.formatBytes(state.latestSnapshot.totalBytes)}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = palette.tertiaryText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    VoidTreemapCanvas(
                        items = state.treemapItems,
                        onRectClick = { rect ->
                            if (rect.isDirectory && !rect.isGroupedOther) {
                                onOpenFolder(rect.id, rect.label)
                            } else if (!rect.isGroupedOther) {
                                state.largestFiles.firstOrNull { it.uri == rect.id }?.let(onOpenFile)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(290.dp)
                    )
                }
                item(key = "cat_header") {
                    Text("CATEGORY BREAKDOWN", style = MaterialTheme.typography.labelMedium, color = palette.tertiaryText)
                }
                items(state.categoryBreakdown, key = { "cat_${it.label}" }) { item ->
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.label, style = MaterialTheme.typography.titleMedium, color = palette.primaryText, modifier = Modifier.weight(1f))
                                Text(
                                    "${FileSizeFormatter.formatBytes(item.bytes)} · ${item.count} files",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = palette.secondaryText
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val barFraction by animateFloatAsState(
                                targetValue = item.fraction.coerceIn(0f, 1f),
                                animationSpec = tween(durationMillis = if (VoidThemeTokens.settings.reducedMotion) 0 else 450),
                                label = "cat_bar_${item.label}"
                            )
                            LinearProgressIndicator(
                                progress = { barFraction },
                                color = palette.accent,
                                trackColor = palette.border,
                                modifier = Modifier.fillMaxWidth().height(4.dp)
                            )
                        }
                    }
                }
            }

            1 -> {
                items(state.largestFolders, key = { "folder_${it.folderUri}" }) { folder ->
                    VoidFolderTile(
                        title = folder.folderName.ifBlank { folder.folderUri.substringAfterLast('/') },
                        subtitle = "${folder.fileCount} files (${folder.directFileCount} direct)",
                        sizeLabel = FileSizeFormatter.formatBytes(folder.totalBytes),
                        onClick = { onOpenFolder(folder.folderUri, folder.folderName) }
                    )
                }
            }

            2 -> {
                items(state.largestFiles, key = { "vfile_${it.id}" }) { node ->
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        VoidFileRow(node = node, onClick = { onOpenFile(node) })
                    }
                }
            }

            3 -> {
                item(key = "cold_note") {
                    Text(
                        "Folders with the oldest modification timestamps in your latest scan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.tertiaryText
                    )
                }
                items(state.coldFolders, key = { "cold_${it.folderUri}" }) { folder ->
                    VoidFolderTile(
                        title = folder.folderName.ifBlank { "Folder" },
                        subtitle = "Last touched ${FileSizeFormatter.formatShortDate(folder.newestModified)}",
                        sizeLabel = FileSizeFormatter.formatBytes(folder.totalBytes),
                        onClick = { onOpenFolder(folder.folderUri, folder.folderName) }
                    )
                }
            }

            4 -> {
                items(state.snapshots, key = { "snap_${it.id}" }) { snap ->
                    val idx = state.snapshots.indexOf(snap)
                    val prev = state.snapshots.getOrNull(idx + 1)
                    val deltaLabel = prev?.let {
                        FileSizeFormatter.formatSignedDelta(snap.totalBytes - it.totalBytes)
                    }
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Scan #${snap.id} · ${snap.status}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText
                                )
                                Text(
                                    "${snap.totalFiles} files · ${FileSizeFormatter.formatDateTime(snap.startedAt)}",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = palette.tertiaryText
                                )
                                if (snap.errorCount > 0 || snap.excludedCount > 0) {
                                    Text(
                                        "${snap.excludedCount} excluded · ${snap.errorCount} inaccessible",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.warning
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    FileSizeFormatter.formatBytes(snap.totalBytes),
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = palette.primaryText
                                )
                                if (deltaLabel != null) {
                                    Text(
                                        deltaLabel,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "vision_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
