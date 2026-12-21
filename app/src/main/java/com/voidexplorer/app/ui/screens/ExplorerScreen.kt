package com.voidexplorer.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.ExplorerViewMode
import com.voidexplorer.app.core.model.SortDirection
import com.voidexplorer.app.core.model.SortField
import com.voidexplorer.app.core.model.StorageRoot
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.ui.components.VoidBreadcrumbBar
import com.voidexplorer.app.ui.components.VoidConfirmDialog
import com.voidexplorer.app.ui.components.VoidEmptyState
import com.voidexplorer.app.ui.components.VoidFileGridCard
import com.voidexplorer.app.ui.components.VoidFileRow
import com.voidexplorer.app.ui.theme.VoidThemeTokens

data class ExplorerUiState(
    val roots: List<StorageRoot> = emptyList(),
    val activeRoot: StorageRoot? = null,
    val activeCategory: VoidFileCategory = VoidFileCategory.ALL,
    val breadcrumbs: List<Pair<String, String>> = emptyList(),
    val items: List<VoidFileNode> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sortField: SortField = SortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASC,
    val clipboardCount: Int = 0,
    val clipboardIsMove: Boolean = false
)

@Composable
fun ExplorerScreen(
    state: ExplorerUiState,
    viewMode: ExplorerViewMode,
    gridColumns: Int,
    onSelectRoot: (StorageRoot) -> Unit,
    onAddSafFolder: () -> Unit,
    onSelectCategory: (VoidFileCategory) -> Unit,
    onCrumbClick: (Int) -> Unit,
    onItemClick: (VoidFileNode) -> Unit,
    onItemLongClick: (VoidFileNode) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onChangeViewMode: (ExplorerViewMode) -> Unit,
    onChangeSort: (SortField, SortDirection) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameSelected: (String) -> Unit,
    onCopySelected: () -> Unit,
    onCutSelected: () -> Unit,
    onPasteHere: () -> Unit,
    onDeleteSelected: (preferVoidBin: Boolean) -> Unit,
    onShareSelected: () -> Unit,
    onBookmarkCurrent: () -> Unit,
    onInspectSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    var showSortMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    val hasSelection = state.selectedIds.isNotEmpty()
    val canSafWrite = state.activeRoot?.isPersistedSaf == true

    Column(modifier = modifier.fillMaxSize()) {
        // Root selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.roots.forEach { root ->
                val active = state.activeRoot?.id == root.id && state.activeCategory == VoidFileCategory.ALL
                Surface(
                    color = if (active) palette.accent.copy(alpha = 0.16f) else palette.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                    modifier = Modifier.clickable { onSelectRoot(root) }
                ) {
                    Text(
                        text = root.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) palette.accent else palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.clickable(onClick = onAddSafFolder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Folder", style = MaterialTheme.typography.labelLarge, color = palette.primaryText)
                }
            }
        }

        // Toolbar / Selection bar
        if (hasSelection) {
            Surface(color = palette.elevatedSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = palette.primaryText)
                    }
                    Text(
                        "${state.selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onSelectAll) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = palette.primaryText)
                    }
                    if (state.selectedIds.size == 1) {
                        IconButton(onClick = {
                            val node = state.items.firstOrNull { it.id in state.selectedIds }
                            inputText = node?.displayName.orEmpty()
                            showRenameDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = palette.primaryText)
                        }
                        IconButton(onClick = onInspectSelected) {
                            Icon(Icons.Rounded.Info, contentDescription = "Details", tint = palette.primaryText)
                        }
                    }
                    IconButton(onClick = onCopySelected) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.primaryText)
                    }
                    IconButton(onClick = onCutSelected) {
                        Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move", tint = palette.primaryText)
                    }
                    IconButton(onClick = onShareSelected) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = palette.primaryText)
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.breadcrumbs.isNotEmpty()) {
                    Box(modifier = Modifier.weight(1f)) {
                        VoidBreadcrumbBar(crumbs = state.breadcrumbs, onCrumbClick = onCrumbClick)
                    }
                } else {
                    Text(
                        text = if (state.activeCategory != VoidFileCategory.ALL) state.activeCategory.label else "Browse",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.secondaryText,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                }

                if (canSafWrite) {
                    IconButton(onClick = onBookmarkCurrent) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = "Bookmark folder", tint = palette.secondaryText)
                    }
                    IconButton(onClick = {
                        inputText = ""
                        showNewFolderDialog = true
                    }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New folder", tint = palette.primaryText)
                    }
                }

                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = palette.secondaryText)
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(palette.elevatedSurface)
                    ) {
                        SortField.entries.forEach { field ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${field.label}${if (state.sortField == field) " (${state.sortDirection.name})" else ""}",
                                        color = if (state.sortField == field) palette.accent else palette.primaryText
                                    )
                                },
                                onClick = {
                                    val nextDir = if (state.sortField == field && state.sortDirection == SortDirection.ASC) {
                                        SortDirection.DESC
                                    } else SortDirection.ASC
                                    onChangeSort(field, nextDir)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                val nextModeIcon = when (viewMode) {
                    ExplorerViewMode.LIST -> Icons.Rounded.ViewHeadline
                    ExplorerViewMode.COMPACT -> Icons.Rounded.GridView
                    ExplorerViewMode.GRID -> Icons.Rounded.ViewAgenda
                }
                IconButton(onClick = {
                    val next = when (viewMode) {
                        ExplorerViewMode.LIST -> ExplorerViewMode.COMPACT
                        ExplorerViewMode.COMPACT -> ExplorerViewMode.GRID
                        ExplorerViewMode.GRID -> ExplorerViewMode.LIST
                    }
                    onChangeViewMode(next)
                }) {
                    Icon(nextModeIcon, contentDescription = "Switch view mode", tint = palette.secondaryText)
                }
            }
        }

        // Clipboard paste banner
        if (state.clipboardCount > 0 && canSafWrite) {
            Surface(color = palette.accent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${state.clipboardCount} item(s) ready to ${if (state.clipboardIsMove) "move" else "copy"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onPasteHere) {
                        Text("Paste Here", color = palette.primaryText)
                    }
                }
            }
        }

        // Category pills when on MediaStore root
        if (state.activeRoot?.isPersistedSaf != true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    VoidFileCategory.ALL,
                    VoidFileCategory.IMAGES,
                    VoidFileCategory.VIDEOS,
                    VoidFileCategory.AUDIO,
                    VoidFileCategory.DOCUMENTS,
                    VoidFileCategory.ARCHIVES,
                    VoidFileCategory.APKS,
                    VoidFileCategory.DOWNLOADS
                ).forEach { cat ->
                    val selected = state.activeCategory == cat
                    Surface(
                        color = if (selected) palette.accent else palette.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                        modifier = Modifier.clickable { onSelectCategory(cat) }
                    ) {
                        Text(
                            cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.onAccent else palette.secondaryText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border.copy(alpha = 0.5f))

        // Main listing
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
                state.errorMessage != null -> VoidEmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Cannot Open Location",
                    description = state.errorMessage,
                    actionLabel = "Add Another Folder",
                    onAction = onAddSafFolder
                )
                state.items.isEmpty() -> VoidEmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = "No Files Found",
                    description = "This folder is empty or needs storage access.",
                    actionLabel = "Add SAF Folder",
                    onAction = onAddSafFolder
                )
                viewMode == ExplorerViewMode.GRID -> LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns.coerceIn(2, 4)),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = state.items,
                        key = { it.id },
                        contentType = { if (it.isDirectory) "folder_grid" else "file_grid" }
                    ) { node ->
                        VoidFileGridCard(
                            node = node,
                            selected = node.id in state.selectedIds,
                            onClick = { onItemClick(node) },
                            onLongClick = { onItemLongClick(node) }
                        )
                    }
                }
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(
                        items = state.items,
                        key = { it.id },
                        contentType = { if (it.isDirectory) "folder_row" else "file_row" }
                    ) { node ->
                        VoidFileRow(
                            node = node,
                            compact = viewMode == ExplorerViewMode.COMPACT,
                            selected = node.id in state.selectedIds,
                            onClick = { onItemClick(node) },
                            onLongClick = { onItemLongClick(node) }
                        )
                        HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = palette.elevatedSurface,
            title = { Text("New Folder", color = palette.primaryText) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(inputText)
                        showNewFolderDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Rename Item", color = palette.primaryText) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameSelected(inputText)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }

    if (showDeleteDialog) {
        val selectedNodes = state.items.filter { it.id in state.selectedIds }
        val totalSize = selectedNodes.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = palette.elevatedSurface,
            title = { Text("Delete ${selectedNodes.size} item(s)?", color = palette.primaryText) },
            text = {
                Text(
                    "Total size: ${FileSizeFormatter.formatBytes(totalSize)}.\nFiles ≤ 100 MB can be staged in VOID Bin (recoverable inside the app). Larger items or folders are deleted permanently where permitted by the storage provider.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        onDeleteSelected(true)
                    }) { Text("VOID Bin", color = palette.accent) }
                    Button(
                        onClick = {
                            showDeleteDialog = false
                            onDeleteSelected(false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.danger)
                    ) { Text("Delete") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel", color = palette.secondaryText) }
            }
        )
    }
}
