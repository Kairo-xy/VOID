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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.SystemStorageInfo
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.local.db.FavouriteEntity
import com.voidexplorer.app.data.local.db.ScanSnapshotEntity
import com.voidexplorer.app.data.scanner.ScanProgress
import com.voidexplorer.app.data.scanner.ScanStateStatus
import com.voidexplorer.app.ui.components.VoidFileRow
import com.voidexplorer.app.ui.components.VoidFolderTile
import com.voidexplorer.app.ui.components.VoidPermissionGate
import com.voidexplorer.app.ui.components.VoidStorageRingCard
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular

data class HomeUiState(
    val systemStorage: SystemStorageInfo = SystemStorageInfo(0L, 0L, 0L),
    val latestSnapshot: ScanSnapshotEntity? = null,
    val previousSnapshot: ScanSnapshotEntity? = null,
    val topGrowingFolder: String? = null,
    val scanProgress: ScanProgress = ScanProgress(),
    val hasAnyAccess: Boolean = false,
    val favourites: List<FavouriteEntity> = emptyList(),
    val recentFiles: List<VoidFileNode> = emptyList(),
    val largestFiles: List<VoidFileNode> = emptyList()
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRequestMediaPermission: () -> Unit,
    onAddSafFolder: () -> Unit,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenCategory: (VoidFileCategory) -> Unit,
    onOpenClean: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenHashLab: () -> Unit,
    onOpenFolderUri: (String, String) -> Unit,
    onOpenFile: (VoidFileNode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val settings = VoidThemeTokens.settings
    val isScanning = state.scanProgress.status == ScanStateStatus.SCANNING

    val visibleModules = settings.homeModulesOrder.filter { it !in settings.hiddenHomeModules }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!state.hasAnyAccess) {
            item(key = "permission_gate") {
                VoidPermissionGate(
                    title = "Grant Storage Access",
                    description = "VOID reads only what you authorize. Grant Media permissions for fast browsing or select a folder via Android's Storage Access Framework for deep scanning and full file operations.",
                    primaryActionLabel = "Allow Media",
                    onPrimaryAction = onRequestMediaPermission,
                    secondaryActionLabel = "Pick Folder (SAF)",
                    onSecondaryAction = onAddSafFolder
                )
            }
        }

        for (moduleId in visibleModules) {
            when (moduleId) {
                "storage_ring" -> item(key = "storage_ring") {
                    val lastLabel = state.latestSnapshot?.completedAt?.let {
                        FileSizeFormatter.formatRelativeTime(it)
                    } ?: "Never"
                    VoidStorageRingCard(
                        systemInfo = state.systemStorage,
                        scannedBytes = if (isScanning) state.scanProgress.bytesIndexed else (state.latestSnapshot?.totalBytes ?: 0L),
                        scannedFiles = if (isScanning) state.scanProgress.filesScanned else (state.latestSnapshot?.totalFiles ?: 0),
                        lastScanLabel = if (isScanning) state.scanProgress.currentFolder else lastLabel,
                        isScanning = isScanning,
                        onScanClick = { if (isScanning) onCancelScan() else onStartScan() }
                    )
                }

                "delta" -> {
                    val latest = state.latestSnapshot
                    val prev = state.previousSnapshot
                    if (latest != null && prev != null) {
                        item(key = "delta_card") {
                            val delta = latest.totalBytes - prev.totalBytes
                            val deltaColor = when {
                                delta > 0L -> palette.warning
                                delta < 0L -> palette.success
                                else -> palette.secondaryText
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
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = deltaColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${FileSizeFormatter.formatSignedDelta(delta)} since last scan",
                                            style = MaterialTheme.typography.titleMedium.tabular(),
                                            color = palette.primaryText
                                        )
                                        val sub = state.topGrowingFolder?.let { "Top folder: $it" }
                                            ?: "Comparing scan #${prev.id} → #${latest.id}"
                                        Text(sub, style = MaterialTheme.typography.labelMedium, color = palette.tertiaryText)
                                    }
                                }
                            }
                        }
                    }
                }

                "categories" -> item(key = "categories") {
                    SectionHeader("Categories")
                    Spacer(modifier = Modifier.height(8.dp))
                    val categories = listOf(
                        Triple(VoidFileCategory.IMAGES, "Images", Icons.Rounded.Image),
                        Triple(VoidFileCategory.VIDEOS, "Videos", Icons.Rounded.VideoFile),
                        Triple(VoidFileCategory.AUDIO, "Audio", Icons.Rounded.AudioFile),
                        Triple(VoidFileCategory.DOCUMENTS, "Docs", Icons.Rounded.Description),
                        Triple(VoidFileCategory.ARCHIVES, "Archives", Icons.Rounded.Archive),
                        Triple(VoidFileCategory.APKS, "APKs", Icons.Rounded.Android),
                        Triple(VoidFileCategory.DOWNLOADS, "Downloads", Icons.Rounded.Download)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { (cat, label, icon) ->
                            CategoryChip(label = label, icon = icon, onClick = { onOpenCategory(cat) })
                        }
                    }
                }

                "quick_actions" -> item(key = "quick_actions") {
                    SectionHeader("Quick Actions")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionTile("Scan", Icons.Rounded.Radar, Modifier.weight(1f)) {
                            if (isScanning) onCancelScan() else onStartScan()
                        }
                        QuickActionTile("Clean", Icons.Rounded.CleaningServices, Modifier.weight(1f), onOpenClean)
                        QuickActionTile("Archive", Icons.Rounded.Archive, Modifier.weight(1f), onOpenArchive)
                        QuickActionTile("Hash", Icons.Rounded.Fingerprint, Modifier.weight(1f), onOpenHashLab)
                    }
                }

                "favourites" -> {
                    if (state.favourites.isNotEmpty()) {
                        item(key = "fav_header") { SectionHeader("Favourite Folders") }
                        items(state.favourites, key = { "fav_${it.uri}" }) { fav ->
                            VoidFolderTile(
                                title = fav.label,
                                subtitle = "Bookmarked location",
                                onClick = { onOpenFolderUri(fav.uri, fav.label) }
                            )
                        }
                    }
                }

                "recent_files" -> {
                    if (state.recentFiles.isNotEmpty()) {
                        item(key = "recent_header") { SectionHeader("Recent Files") }
                        items(state.recentFiles.take(5), key = { "recent_${it.id}" }) { node ->
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                VoidFileRow(
                                    node = node,
                                    compact = true,
                                    onClick = { onOpenFile(node) }
                                )
                            }
                        }
                    }
                }

                "largest_files" -> {
                    if (state.largestFiles.isNotEmpty()) {
                        item(key = "largest_header") { SectionHeader("Largest Scanned Files") }
                        items(state.largestFiles.take(5), key = { "large_${it.id}" }) { node ->
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                VoidFileRow(
                                    node = node,
                                    compact = true,
                                    onClick = { onOpenFile(node) }
                                )
                            }
                        }
                    } else if (state.hasAnyAccess && state.latestSnapshot == null) {
                        item(key = "empty_scan_hint") {
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth().clickable { onAddSafFolder() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.accent)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Add a SAF Folder for Deep Analysis", style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                        Text("Unlocks full folder sizes, treemap drill-down & file ops", style = MaterialTheme.typography.labelMedium, color = palette.tertiaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_pad") { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = VoidThemeTokens.palette
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = palette.tertiaryText
    )
}

@Composable
private fun CategoryChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText, maxLines = 1)
        }
    }
}
