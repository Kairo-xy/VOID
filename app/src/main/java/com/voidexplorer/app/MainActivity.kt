package com.voidexplorer.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voidexplorer.app.data.ops.FileOperationStatus
import com.voidexplorer.app.ui.VoidMainViewModel
import com.voidexplorer.app.ui.components.VoidActionSheet
import com.voidexplorer.app.ui.components.VoidBottomBar
import com.voidexplorer.app.ui.components.VoidNavItem
import com.voidexplorer.app.ui.components.VoidOperationsBanner
import com.voidexplorer.app.ui.components.VoidTopBar
import com.voidexplorer.app.ui.screens.CleanScreen
import com.voidexplorer.app.ui.screens.ExplorerScreen
import com.voidexplorer.app.ui.screens.FilePreviewDialog
import com.voidexplorer.app.ui.screens.HomeScreen
import com.voidexplorer.app.ui.screens.LabScreen
import com.voidexplorer.app.ui.screens.SearchScreen
import com.voidexplorer.app.ui.screens.SettingsScreen
import com.voidexplorer.app.ui.screens.VisionScreen
import com.voidexplorer.app.ui.theme.VoidMotion
import com.voidexplorer.app.ui.theme.VoidTheme
import com.voidexplorer.app.ui.theme.VoidThemeTokens

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoidAppRoot()
        }
    }
}

@Composable
private fun VoidAppRoot(vm: VoidMainViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by vm.settings.collectAsState()
    val homeState by vm.homeState.collectAsState()
    val explorerState by vm.explorerState.collectAsState()
    val visionState by vm.visionState.collectAsState()
    val cleanState by vm.cleanState.collectAsState()
    val labState by vm.labState.collectAsState()
    val tasks by vm.operationTasks.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val searchHistory by vm.searchHistory.collectAsState()
    val previewNode by vm.previewNode.collectAsState()

    var selectedTab by remember { mutableStateOf("home") }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var voidBinCount by remember { mutableIntStateOf(vm.fileOperations.listVoidBinFiles().size) }

    // Android Activity Result Launchers (strictly Scoped Storage compliant)
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshAll()
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) vm.onSafTreeGranted(uri)
    }

    val labInspectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.inspectPickedUri(uri)
    }

    val compareALauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.pickCompareA(uri)
    }

    val compareBLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.pickCompareB(uri)
    }

    val archiveInspectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.inspectArchiveUri(uri)
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) vm.createZipAtUri(uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) vm.exportReport(uri, asJson = false)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) vm.exportReport(uri, asJson = true)
    }

    val navItems = remember(settings.showVisionTab, settings.showCleanTab, settings.showLabTab, settings.bottomTabOrder) {
        val map = buildMap {
            put("home", VoidNavItem("home", "Home", Icons.Rounded.Home))
            put("explorer", VoidNavItem("explorer", "Explorer", Icons.Rounded.Folder))
            if (settings.showVisionTab) put("vision", VoidNavItem("vision", "Vision", Icons.Rounded.Radar))
            if (settings.showCleanTab) put("clean", VoidNavItem("clean", "Clean", Icons.Rounded.CleaningServices))
            if (settings.showLabTab) put("lab", VoidNavItem("lab", "Lab", Icons.Rounded.Science))
        }
        settings.bottomTabOrder.mapNotNull { map[it] }.ifEmpty { listOf(map.getValue("home"), map.getValue("explorer")) }
    }

    val activeTask = tasks.firstOrNull {
        it.status == FileOperationStatus.RUNNING || it.status == FileOperationStatus.QUEUED
    }
    val activeQueueCount = tasks.count {
        it.status == FileOperationStatus.RUNNING || it.status == FileOperationStatus.QUEUED
    }

    VoidTheme(settings = settings) {
        val palette = VoidThemeTokens.palette
        Surface(color = palette.canvas, modifier = Modifier.fillMaxSize()) {
            when {
                showSearch -> SearchScreen(
                    query = searchQuery,
                    results = searchResults,
                    history = searchHistory,
                    onQueryChange = vm::updateSearchQuery,
                    onSubmitQuery = vm::commitSearchHistory,
                    onClearHistory = vm::clearSearchHistory,
                    onOpenFile = { node ->
                        showSearch = false
                        vm.openPreview(node)
                    },
                    onBack = { showSearch = false }
                )

                showSettings -> SettingsScreen(
                    settings = settings,
                    prefs = vm.preferences,
                    scope = scope,
                    voidBinCount = voidBinCount,
                    onClearVoidBin = {
                        vm.fileOperations.clearVoidBin()
                        voidBinCount = 0
                    },
                    onBack = { showSettings = false }
                )

                else -> Column(modifier = Modifier.fillMaxSize()) {
                    val (title, subtitle) = when (selectedTab) {
                        "home" -> "VOID" to "See beyond your storage."
                        "explorer" -> "Explorer" to (explorerState.activeRoot?.label ?: "Local storage")
                        "vision" -> "Vision" to "Storage intelligence"
                        "clean" -> "Clean" to "Safe review-first discovery"
                        "lab" -> "Lab" to "Power-user toolkit"
                        else -> "VOID" to null
                    }
                    VoidTopBar(
                        title = title,
                        subtitle = subtitle,
                        activeQueueCount = activeQueueCount,
                        onSearchClick = { showSearch = true },
                        onQueueClick = { showQueueSheet = true },
                        onSettingsClick = {
                            voidBinCount = vm.fileOperations.listVoidBinFiles().size
                            showSettings = true
                        }
                    )
                    VoidOperationsBanner(
                        activeTask = activeTask,
                        onCancel = vm.fileOperations::cancelTask,
                        onOpenQueue = { showQueueSheet = true }
                    )

                    val tabFade = VoidMotion.tabFadeDuration(settings.reducedMotion)
                    val tabOrder = navItems.map { it.route }
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (settings.reducedMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                val fromIdx = tabOrder.indexOf(initialState).coerceAtLeast(0)
                                val toIdx = tabOrder.indexOf(targetState).coerceAtLeast(0)
                                val forward = toIdx >= fromIdx
                                (fadeIn(tween(tabFade)) + slideInHorizontally(tween(tabFade)) {
                                    if (forward) it / 16 else -it / 16
                                }) togetherWith (fadeOut(tween(tabFade / 2)) + slideOutHorizontally(tween(tabFade)) {
                                    if (forward) -it / 16 else it / 16
                                })
                            }
                        },
                        label = "void_tab_transition",
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { activeTab ->
                        when (activeTab) {
                            "home" -> HomeScreen(
                                state = homeState,
                                onRequestMediaPermission = {
                                    mediaPermissionLauncher.launch(vm.storageRepository.requiredMediaPermissions())
                                },
                                onAddSafFolder = { safTreeLauncher.launch(null) },
                                onStartScan = vm::startScan,
                                onCancelScan = vm::cancelScan,
                                onOpenCategory = { cat ->
                                    vm.openCategoryInExplorer(cat)
                                    selectedTab = "explorer"
                                },
                                onOpenClean = { selectedTab = "clean" },
                                onOpenArchive = {
                                    selectedTab = "lab"
                                    archiveInspectLauncher.launch(arrayOf("application/zip", "*/*"))
                                },
                                onOpenHashLab = {
                                    selectedTab = "lab"
                                    labInspectLauncher.launch(arrayOf("*/*"))
                                },
                                onOpenFolderUri = { uri, label ->
                                    vm.openFolderByUri(uri, label)
                                    selectedTab = "explorer"
                                },
                                onOpenFile = vm::openPreview
                            )

                            "explorer" -> ExplorerScreen(
                                state = explorerState,
                                viewMode = settings.explorerViewMode,
                                gridColumns = settings.gridColumns,
                                onSelectRoot = vm::openRoot,
                                onAddSafFolder = { safTreeLauncher.launch(null) },
                                onSelectCategory = vm::openCategoryInExplorer,
                                onCrumbClick = vm::onCrumbClick,
                                onItemClick = vm::onExplorerItemClick,
                                onItemLongClick = vm::toggleExplorerSelection,
                                onClearSelection = vm::clearExplorerSelection,
                                onSelectAll = vm::selectAllExplorer,
                                onChangeViewMode = { mode -> scope.launch { vm.preferences.setExplorerViewMode(mode) } },
                                onChangeSort = vm::changeSort,
                                onCreateFolder = vm::createFolderHere,
                                onRenameSelected = vm::renameSelected,
                                onCopySelected = { vm.copySelectedToClipboard(isMove = false) },
                                onCutSelected = { vm.copySelectedToClipboard(isMove = true) },
                                onPasteHere = vm::pasteClipboardHere,
                                onDeleteSelected = vm::deleteExplorerSelected,
                                onShareSelected = {
                                    val nodes = explorerState.items.filter { it.id in explorerState.selectedIds }
                                    vm.getShareIntent(nodes)?.let {
                                        runCatching { context.startActivity(Intent.createChooser(it, "Share via")) }
                                    }
                                },
                                onBookmarkCurrent = vm::bookmarkCurrentFolder,
                                onInspectSelected = {
                                    vm.sendSelectedToLab()
                                    selectedTab = "lab"
                                }
                            )

                            "vision" -> VisionScreen(
                                state = visionState,
                                onStartScan = vm::startScan,
                                onOpenFolder = { uri, label ->
                                    vm.openFolderByUri(uri, label)
                                    selectedTab = "explorer"
                                },
                                onOpenFile = vm::openPreview
                            )

                            "clean" -> CleanScreen(
                                state = cleanState,
                                onStartScan = vm::startScan,
                                onRunDuplicateFinder = vm::runDuplicateFinder,
                                onChangeLargeThreshold = vm::changeLargeThreshold,
                                onToggleSelectUri = vm::toggleCleanSelection,
                                onClearSelection = vm::clearCleanSelection,
                                onExecuteDelete = vm::deleteCleanSelected,
                                onOpenFile = vm::openPreview
                            )

                            "lab" -> LabScreen(
                                state = labState,
                                onPickFileForInspect = { labInspectLauncher.launch(arrayOf("*/*")) },
                                onComputeHash = vm::computeLabHash,
                                onPickCompareA = { compareALauncher.launch(arrayOf("*/*")) },
                                onPickCompareB = { compareBLauncher.launch(arrayOf("*/*")) },
                                onRunCompare = vm::runCompare,
                                onPickArchiveToInspect = { archiveInspectLauncher.launch(arrayOf("application/zip", "*/*")) },
                                onPickZipToCreate = { createZipLauncher.launch("void_archive.zip") },
                                onExportCsv = { exportCsvLauncher.launch("void_storage_report.csv") },
                                onExportJson = { exportJsonLauncher.launch("void_storage_report.json") },
                                onExecuteBatchRename = vm::applyBatchRename
                            )
                        }
                    }

                    VoidBottomBar(
                        items = navItems,
                        selectedRoute = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }
            }

            // Built-in File Preview Dialog
            previewNode?.let { node ->
                FilePreviewDialog(
                    node = node,
                    storageRepository = vm.storageRepository,
                    archiveEngine = vm.archiveEngine,
                    onShare = {
                        vm.getShareIntent(listOf(node))?.let {
                            runCatching { context.startActivity(Intent.createChooser(it, "Share via")) }
                        }
                    },
                    onOpenWith = {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(node.uri), node.mimeType.ifBlank { "*/*" })
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
                    },
                    onDismiss = vm::closePreview
                )
            }

            // Operations Queue Sheet
            if (showQueueSheet) {
                VoidActionSheet(
                    title = "Operations Queue",
                    onDismiss = { showQueueSheet = false }
                ) {
                    if (tasks.isEmpty()) {
                        Text("No recent file operations.", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                    } else {
                        TextButton(onClick = vm.fileOperations::dismissCompleted) {
                            Text("Clear Finished", color = palette.accent)
                        }
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(tasks, key = { it.id }) { task ->
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    Text("${task.title} (${task.status.name})", style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                    Text("${task.processedItems}/${task.totalItems} · ${task.currentFile}", style = MaterialTheme.typography.labelSmall, color = palette.tertiaryText)
                                    if (task.status == FileOperationStatus.RUNNING) {
                                        LinearProgressIndicator(
                                            progress = { if (task.totalItems > 0) task.processedItems.toFloat() / task.totalItems else 0f },
                                            color = palette.accent,
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                        )
                                        TextButton(onClick = { vm.fileOperations.cancelTask(task.id) }) {
                                            Text("Cancel", color = palette.danger)
                                        }
                                    }
                                    if (task.failures.isNotEmpty()) {
                                        Text(task.failures.joinToString("\n"), style = MaterialTheme.typography.labelSmall, color = palette.danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
