package com.voidexplorer.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voidexplorer.app.VoidApplication
import com.voidexplorer.app.core.model.SortDirection
import com.voidexplorer.app.core.model.SortField
import com.voidexplorer.app.core.model.StorageRoot
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileFlags
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.archive.VoidArchiveEngine
import com.voidexplorer.app.data.local.db.FavouriteEntity
import com.voidexplorer.app.data.local.db.FileIndexEntity
import com.voidexplorer.app.data.local.db.RecentAccessEntity
import com.voidexplorer.app.data.local.db.SearchHistoryEntity
import com.voidexplorer.app.data.local.prefs.VoidSettings
import com.voidexplorer.app.data.ops.FileOperationTask
import com.voidexplorer.app.data.scanner.ScanProgress
import com.voidexplorer.app.data.storage.StreamingHasher
import com.voidexplorer.app.domain.clean.DuplicateDetector
import com.voidexplorer.app.domain.lab.BatchRenameOptions
import com.voidexplorer.app.domain.lab.BatchRenamePlanner
import com.voidexplorer.app.domain.search.SearchQueryParser
import com.voidexplorer.app.domain.treemap.TreemapInput
import com.voidexplorer.app.ui.screens.CategoryBreakdownItem
import com.voidexplorer.app.ui.screens.CleanUiState
import com.voidexplorer.app.ui.screens.ExplorerUiState
import com.voidexplorer.app.ui.screens.HomeUiState
import com.voidexplorer.app.ui.screens.LabUiState
import com.voidexplorer.app.ui.screens.VisionUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class VoidMainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VoidApplication
    val container = app.container
    val database = container.database
    val preferences = container.preferences
    val storageRepository = container.storageRepository
    val fileOperations = container.fileOperations
    val scannerEngine = container.scannerEngine
    val archiveEngine = VoidArchiveEngine(application)
    val hasher = StreamingHasher(application)
    private val duplicateDetector = DuplicateDetector(hasher)

    val settings: StateFlow<VoidSettings> = preferences.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        VoidSettings()
    )

    val scanProgress: StateFlow<ScanProgress> = scannerEngine.progress
    val operationTasks: StateFlow<List<FileOperationTask>> = fileOperations.tasks
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = database.searchHistoryDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _explorerState = MutableStateFlow(ExplorerUiState())
    val explorerState: StateFlow<ExplorerUiState> = _explorerState.asStateFlow()

    private val _visionState = MutableStateFlow(VisionUiState())
    val visionState: StateFlow<VisionUiState> = _visionState.asStateFlow()

    private val _cleanState = MutableStateFlow(CleanUiState())
    val cleanState: StateFlow<CleanUiState> = _cleanState.asStateFlow()

    private val _labState = MutableStateFlow(LabUiState())
    val labState: StateFlow<LabUiState> = _labState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<VoidFileNode>>(emptyList())
    val searchResults: StateFlow<List<VoidFileNode>> = _searchResults.asStateFlow()

    private val _previewNode = MutableStateFlow<VoidFileNode?>(null)
    val previewNode: StateFlow<VoidFileNode?> = _previewNode.asStateFlow()

    private var clipboardNodes: List<VoidFileNode> = emptyList()
    private var clipboardIsMove: Boolean = false
    private var currentDirUri: Uri? = null
    private var currentTreeUri: Uri? = null

    init {
        refreshAll()
        observeDatabaseStreams()
    }

    private fun observeDatabaseStreams() {
        viewModelScope.launch {
            database.favouriteDao().observeAll().collect { favs ->
                _homeState.update { it.copy(favourites = favs) }
            }
        }
        viewModelScope.launch {
            database.scanSnapshotDao().observeLatestTwoCompleted().collect { snaps ->
                val latest = snaps.firstOrNull()
                val prev = snaps.getOrNull(1)
                _homeState.update { it.copy(latestSnapshot = latest, previousSnapshot = prev) }
                if (latest != null) loadSnapshotDerivedData(latest.id)
            }
        }
        viewModelScope.launch {
            database.scanSnapshotDao().observeAll().collect { all ->
                _visionState.update { it.copy(snapshots = all) }
            }
        }
        viewModelScope.launch {
            database.scanLogDao().observeLatest().collect { logs ->
                _labState.update { it.copy(scanLogs = logs) }
            }
        }
        viewModelScope.launch {
            scannerEngine.progress.collect { p ->
                _homeState.update { it.copy(scanProgress = p) }
            }
        }
    }

    fun refreshAll() {
        val sysInfo = storageRepository.getSystemStorageInfo()
        val roots = storageRepository.getAllAvailableRoots()
        val hasAccess = storageRepository.getPersistedSafRoots().isNotEmpty() || storageRepository.hasMediaReadPermission()
        _homeState.update { it.copy(systemStorage = sysInfo, hasAnyAccess = hasAccess) }
        _explorerState.update { state ->
            val active = state.activeRoot?.takeIf { cur -> roots.any { it.id == cur.id } } ?: roots.firstOrNull()
            state.copy(roots = roots, activeRoot = active)
        }
        val active = _explorerState.value.activeRoot
        if (active != null && _explorerState.value.items.isEmpty()) {
            openRoot(active)
        }
    }

    fun onSafTreeGranted(treeUri: Uri) {
        storageRepository.persistSafTreePermission(treeUri)
        val roots = storageRepository.getAllAvailableRoots()
        val matched = roots.firstOrNull { it.uri == treeUri.toString() }
        _homeState.update { it.copy(hasAnyAccess = true) }
        _explorerState.update { it.copy(roots = roots) }
        if (matched != null) openRoot(matched)
    }

    fun startScan() {
        scannerEngine.startScan {
            viewModelScope.launch {
                val latest = database.scanSnapshotDao().getLatestCompleted()
                if (latest != null) loadSnapshotDerivedData(latest.id)
            }
        }
    }

    fun cancelScan() {
        scannerEngine.cancelScan()
    }

    private fun loadSnapshotDerivedData(scanId: Long) {
        viewModelScope.launch {
            val latestSnap = database.scanSnapshotDao().getById(scanId)
            val largestEntities = database.fileIndexDao().getLargestFiles(scanId, 100)
            val recentEntities = database.fileIndexDao().getRecentFiles(scanId, 20)
            val largestFolders = database.folderRollupDao().getLargestFolders(scanId, 80)
            val emptyFolders = database.folderRollupDao().getEmptyFolders(scanId)
            val coldFolders = database.folderRollupDao().getColdFolders(scanId, 40)
            val extStats = database.fileIndexDao().getExtensionStats(scanId)

            val largestNodes = largestEntities.map { it.toNode() }
            val recentNodes = recentEntities.map { it.toNode() }

            // Category breakdown from extension stats
            val catTotals = mutableMapOf<String, Pair<Long, Int>>()
            var grandTotal = 0L
            for (stat in extStats) {
                grandTotal += stat.totalBytes
                val cat = FileSizeFormatter.classifyCategory(stat.extension).label
                val cur = catTotals[cat] ?: (0L to 0)
                catTotals[cat] = (cur.first + stat.totalBytes) to (cur.second + stat.fileCount)
            }
            val breakdown = catTotals.entries
                .sortedByDescending { it.value.first }
                .map { (label, pair) ->
                    CategoryBreakdownItem(
                        label = label,
                        bytes = pair.first,
                        count = pair.second,
                        fraction = if (grandTotal > 0L) (pair.first.toDouble() / grandTotal.toDouble()).toFloat() else 0f
                    )
                }

            val treemapInputs = if (largestFolders.isNotEmpty()) {
                largestFolders.take(28).map { f ->
                    TreemapInput(
                        id = f.folderUri,
                        label = f.folderName.ifBlank { f.folderUri.substringAfterLast('/') },
                        valueBytes = f.totalBytes,
                        isDirectory = true,
                        colorKey = "folder"
                    )
                }
            } else {
                largestNodes.take(28).map { n ->
                    TreemapInput(
                        id = n.uri,
                        label = n.displayName,
                        valueBytes = n.sizeBytes,
                        isDirectory = false,
                        colorKey = FileSizeFormatter.classifyCategory(n.extension, n.mimeType).queryToken
                    )
                }
            }

            _homeState.update {
                it.copy(
                    recentFiles = recentNodes,
                    largestFiles = largestNodes,
                    topGrowingFolder = largestFolders.firstOrNull()?.folderName
                )
            }
            _visionState.update {
                it.copy(
                    latestSnapshot = latestSnap,
                    largestFolders = largestFolders,
                    largestFiles = largestNodes,
                    coldFolders = coldFolders,
                    categoryBreakdown = breakdown,
                    treemapItems = treemapInputs
                )
            }
            _labState.update { it.copy(extensionStats = extStats) }

            refreshCleanData(scanId)
        }
    }

    private suspend fun refreshCleanData(scanId: Long) {
        val largeThreshold = _cleanState.value.largeThresholdBytes
        val days = _cleanState.value.oldDownloadDays
        val cutoffMs = System.currentTimeMillis() - (days.toLong() * 86_400_000L)

        val large = database.fileIndexDao().getFilesLargerThan(scanId, largeThreshold).map { it.toNode() }
        val apks = database.fileIndexDao().getFilesByExtensions(scanId, listOf("apk", "apks", "xapk")).map { it.toNode() }
        val oldFiles = database.fileIndexDao().getFilesOlderThan(scanId, cutoffMs)
            .filter { it.parentUri.contains("download", ignoreCase = true) }
            .map { it.toNode() }
        val empties = database.folderRollupDao().getEmptyFolders(scanId)

        _cleanState.update {
            it.copy(
                hasScan = true,
                largeFiles = large,
                apkFiles = apks,
                oldDownloads = oldFiles,
                emptyFolders = empties
            )
        }
    }

    fun changeLargeThreshold(bytes: Long) {
        _cleanState.update { it.copy(largeThresholdBytes = bytes) }
        viewModelScope.launch {
            preferences.setLargeFileThreshold(bytes)
            database.scanSnapshotDao().getLatestCompleted()?.let { refreshCleanData(it.id) }
        }
    }

    fun runDuplicateFinder() {
        viewModelScope.launch {
            val latest = database.scanSnapshotDao().getLatestCompleted() ?: return@launch
            _cleanState.update { it.copy(isFindingDuplicates = true, duplicateProgress = null) }
            val candidates = database.fileIndexDao().getAllNonEmptyFiles(latest.id).map { it.toNode() }
            val groups = duplicateDetector.findDuplicates(candidates) { prog ->
                _cleanState.update { it.copy(duplicateProgress = prog) }
            }
            _cleanState.update { it.copy(isFindingDuplicates = false, duplicateGroups = groups) }
        }
    }

    fun toggleCleanSelection(uri: String) {
        _cleanState.update { state ->
            val next = if (uri in state.selectedUris) state.selectedUris - uri else state.selectedUris + uri
            state.copy(selectedUris = next)
        }
    }

    fun clearCleanSelection() {
        _cleanState.update { it.copy(selectedUris = emptySet()) }
    }

    fun deleteCleanSelected(preferVoidBin: Boolean) {
        val s = _cleanState.value
        val map = buildMap {
            s.largeFiles.forEach { put(it.uri, it) }
            s.duplicateGroups.flatMap { it.files }.forEach { put(it.uri, it) }
            s.oldDownloads.forEach { put(it.uri, it) }
            s.apkFiles.forEach { put(it.uri, it) }
        }
        val nodes = s.selectedUris.mapNotNull { map[it] }
        if (nodes.isEmpty()) return
        fileOperations.enqueueDelete(nodes, preferVoidBin) {
            viewModelScope.launch {
                _cleanState.update { it.copy(selectedUris = emptySet()) }
                database.scanSnapshotDao().getLatestCompleted()?.let { loadSnapshotDerivedData(it.id) }
            }
        }
    }

    // Explorer operations
    fun openRoot(root: StorageRoot) {
        _explorerState.update {
            it.copy(
                activeRoot = root,
                activeCategory = VoidFileCategory.ALL,
                selectedIds = emptySet(),
                errorMessage = null
            )
        }
        if (root.isPersistedSaf) {
            val treeUri = Uri.parse(root.uri)
            val docUri = storageRepository.toDocumentUriFromTree(treeUri)
            currentTreeUri = treeUri
            currentDirUri = docUri
            _explorerState.update { it.copy(breadcrumbs = listOf(root.label to docUri.toString())) }
            loadSafDirectory(treeUri, docUri)
        } else {
            currentTreeUri = null
            currentDirUri = null
            _explorerState.update { it.copy(breadcrumbs = listOf("MediaStore" to "mediastore://all")) }
            loadMediaStoreCategory(VoidFileCategory.ALL)
        }
    }

    fun openCategoryInExplorer(category: VoidFileCategory) {
        val msRoot = _explorerState.value.roots.firstOrNull { !it.isPersistedSaf }
        _explorerState.update {
            it.copy(
                activeRoot = msRoot ?: it.activeRoot,
                activeCategory = category,
                breadcrumbs = listOf(category.label to "mediastore://${category.name.lowercase()}"),
                selectedIds = emptySet()
            )
        }
        loadMediaStoreCategory(category)
    }

    fun openFolderByUri(uriString: String, label: String) {
        val safRoots = storageRepository.getPersistedSafRoots()
        val matchingRoot = safRoots.firstOrNull { uriString.startsWith(it.uri.substringBefore("/tree/")) || uriString == it.uri }
            ?: safRoots.firstOrNull()
        if (matchingRoot != null && uriString.startsWith("content://")) {
            val treeUri = Uri.parse(matchingRoot.uri)
            val dirUri = Uri.parse(uriString)
            currentTreeUri = treeUri
            currentDirUri = dirUri
            _explorerState.update {
                it.copy(
                    activeRoot = matchingRoot,
                    breadcrumbs = listOf(matchingRoot.label to storageRepository.toDocumentUriFromTree(treeUri).toString(), label to uriString)
                )
            }
            loadSafDirectory(treeUri, dirUri)
        }
    }

    private fun loadSafDirectory(treeUri: Uri, dirUri: Uri) {
        viewModelScope.launch {
            _explorerState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = storageRepository.listSafChildren(treeUri, dirUri, showHidden = settings.value.showHiddenFiles)
            result.onSuccess { list ->
                val sorted = sortNodes(list, _explorerState.value.sortField, _explorerState.value.sortDirection, settings.value.foldersFirst)
                _explorerState.update { it.copy(isLoading = false, items = sorted, errorMessage = null) }
            }.onFailure { err ->
                _explorerState.update { it.copy(isLoading = false, items = emptyList(), errorMessage = err.message ?: "Unable to read folder") }
            }
        }
    }

    private fun loadMediaStoreCategory(category: VoidFileCategory) {
        viewModelScope.launch {
            _explorerState.update { it.copy(isLoading = true, errorMessage = null) }
            val items = storageRepository.queryMediaStoreCategory(category, showHidden = settings.value.showHiddenFiles)
            val sorted = sortNodes(items, _explorerState.value.sortField, _explorerState.value.sortDirection, settings.value.foldersFirst)
            _explorerState.update { it.copy(isLoading = false, items = sorted, errorMessage = null) }
        }
    }

    fun onExplorerItemClick(node: VoidFileNode) {
        val currentSelected = _explorerState.value.selectedIds
        if (currentSelected.isNotEmpty()) {
            toggleExplorerSelection(node)
            return
        }
        if (node.isDirectory) {
            val tree = currentTreeUri ?: return
            val nextUri = Uri.parse(node.uri)
            currentDirUri = nextUri
            _explorerState.update {
                it.copy(breadcrumbs = it.breadcrumbs + (node.displayName to node.uri))
            }
            loadSafDirectory(tree, nextUri)
        } else {
            openPreview(node)
        }
    }

    fun toggleExplorerSelection(node: VoidFileNode) {
        _explorerState.update { state ->
            val next = if (node.id in state.selectedIds) state.selectedIds - node.id else state.selectedIds + node.id
            state.copy(selectedIds = next)
        }
    }

    fun clearExplorerSelection() = _explorerState.update { it.copy(selectedIds = emptySet()) }
    fun selectAllExplorer() = _explorerState.update { it.copy(selectedIds = it.items.map { n -> n.id }.toSet()) }

    fun onCrumbClick(index: Int) {
        val crumbs = _explorerState.value.breadcrumbs
        if (index !in crumbs.indices) return
        val target = crumbs[index]
        val tree = currentTreeUri ?: return
        val dirUri = Uri.parse(target.second)
        currentDirUri = dirUri
        _explorerState.update { it.copy(breadcrumbs = crumbs.take(index + 1), selectedIds = emptySet()) }
        loadSafDirectory(tree, dirUri)
    }

    fun changeSort(field: SortField, direction: SortDirection) {
        _explorerState.update { state ->
            state.copy(
                sortField = field,
                sortDirection = direction,
                items = sortNodes(state.items, field, direction, settings.value.foldersFirst)
            )
        }
    }

    private fun sortNodes(
        nodes: List<VoidFileNode>,
        field: SortField,
        direction: SortDirection,
        foldersFirst: Boolean
    ): List<VoidFileNode> {
        val baseComparator: Comparator<VoidFileNode> = when (field) {
            SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.DATE -> compareBy { it.lastModifiedMs }
            SortField.EXTENSION -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.extension }
        }
        val directed = if (direction == SortDirection.DESC) baseComparator.reversed() else baseComparator
        val finalComparator = if (foldersFirst) {
            compareByDescending<VoidFileNode> { it.isDirectory }.then(directed)
        } else directed
        return nodes.sortedWith(finalComparator)
    }

    fun createFolderHere(name: String) {
        val parent = currentDirUri ?: return
        val tree = currentTreeUri ?: return
        viewModelScope.launch {
            fileOperations.createFolder(parent, name)
                .onSuccess { loadSafDirectory(tree, parent) }
                .onFailure { err -> _explorerState.update { it.copy(errorMessage = err.message) } }
        }
    }

    fun renameSelected(newName: String) {
        val node = _explorerState.value.items.firstOrNull { it.id in _explorerState.value.selectedIds } ?: return
        viewModelScope.launch {
            fileOperations.renameNode(node, newName).onSuccess {
                clearExplorerSelection()
                reloadCurrentExplorerLocation()
            }
        }
    }

    fun copySelectedToClipboard(isMove: Boolean) {
        val nodes = _explorerState.value.items.filter { it.id in _explorerState.value.selectedIds }
        if (nodes.isEmpty()) return
        clipboardNodes = nodes
        clipboardIsMove = isMove
        _explorerState.update {
            it.copy(
                selectedIds = emptySet(),
                clipboardCount = nodes.size,
                clipboardIsMove = isMove
            )
        }
    }

    fun pasteClipboardHere() {
        val tree = currentTreeUri ?: return
        val parent = currentDirUri ?: return
        if (clipboardNodes.isEmpty()) return
        fileOperations.enqueueCopyOrMove(
            nodes = clipboardNodes,
            destTreeUri = tree,
            destParentDocUri = parent,
            isMove = clipboardIsMove
        ) {
            viewModelScope.launch { reloadCurrentExplorerLocation() }
        }
        clipboardNodes = emptyList()
        _explorerState.update { it.copy(clipboardCount = 0) }
    }

    fun deleteExplorerSelected(preferVoidBin: Boolean) {
        val nodes = _explorerState.value.items.filter { it.id in _explorerState.value.selectedIds }
        if (nodes.isEmpty()) return
        fileOperations.enqueueDelete(nodes, preferVoidBin) {
            viewModelScope.launch {
                clearExplorerSelection()
                reloadCurrentExplorerLocation()
            }
        }
    }

    fun bookmarkCurrentFolder() {
        val crumb = _explorerState.value.breadcrumbs.lastOrNull() ?: return
        viewModelScope.launch {
            database.favouriteDao().upsert(FavouriteEntity(uri = crumb.second, label = crumb.first))
        }
    }

    fun sendSelectedToLab() {
        val nodes = _explorerState.value.items.filter { it.id in _explorerState.value.selectedIds }
        if (nodes.isEmpty()) return
        _labState.update {
            it.copy(
                inspectedNode = nodes.first(),
                renameTargets = nodes,
                statusMessage = "${nodes.size} item(s) loaded into Lab"
            )
        }
        clearExplorerSelection()
    }

    private fun reloadCurrentExplorerLocation() {
        val tree = currentTreeUri
        val dir = currentDirUri
        if (tree != null && dir != null) {
            loadSafDirectory(tree, dir)
        } else {
            loadMediaStoreCategory(_explorerState.value.activeCategory)
        }
    }

    // Preview & Search
    fun openPreview(node: VoidFileNode) {
        _previewNode.value = node
        viewModelScope.launch {
            database.recentAccessDao().upsert(
                RecentAccessEntity(uri = node.uri, name = node.displayName, mime = node.mimeType, sizeBytes = node.sizeBytes)
            )
        }
    }

    fun closePreview() {
        _previewNode.value = null
    }

    fun updateSearchQuery(raw: String) {
        _searchQuery.value = raw
        if (raw.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            val parsed = SearchQueryParser.parse(raw)
            val latest = database.scanSnapshotDao().getLatestCompleted()
            val pool = if (latest != null) {
                database.fileIndexDao().getAllFilesLimited(latest.id, 1500).map { it.toNode() }
            } else {
                storageRepository.queryMediaStoreCategory(VoidFileCategory.ALL, limit = 500)
            }
            _searchResults.value = pool.filter { SearchQueryParser.matches(it, parsed) }.take(200)
        }
    }

    fun commitSearchHistory(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            database.searchHistoryDao().upsert(SearchHistoryEntity(query = trimmed))
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { database.searchHistoryDao().clearAll() }
    }

    // Lab actions
    fun inspectPickedUri(uri: Uri) {
        viewModelScope.launch {
            val meta = storageRepository.getFileMetadata(uri)
            _labState.update { it.copy(inspectedNode = meta, computedHash = null) }
        }
    }

    fun computeLabHash(algorithm: String) {
        val node = _labState.value.inspectedNode ?: return
        viewModelScope.launch {
            _labState.update { it.copy(isHashing = true, hashAlgorithm = algorithm, computedHash = null) }
            val result = hasher.computeStreamHash(Uri.parse(node.uri), algorithm)
            _labState.update {
                it.copy(
                    isHashing = false,
                    computedHash = result,
                    statusMessage = if (result != null) "$algorithm computed" else "Could not read file"
                )
            }
        }
    }

    fun pickCompareA(uri: Uri) {
        viewModelScope.launch {
            val meta = storageRepository.getFileMetadata(uri)
            _labState.update { it.copy(compareNodeA = meta, compareResult = null) }
        }
    }

    fun pickCompareB(uri: Uri) {
        viewModelScope.launch {
            val meta = storageRepository.getFileMetadata(uri)
            _labState.update { it.copy(compareNodeB = meta, compareResult = null) }
        }
    }

    fun runCompare() {
        val a = _labState.value.compareNodeA ?: return
        val b = _labState.value.compareNodeB ?: return
        viewModelScope.launch {
            if (a.sizeBytes != b.sizeBytes) {
                _labState.update {
                    it.copy(compareResult = "Different sizes (${FileSizeFormatter.formatExactBytes(a.sizeBytes)} vs ${FileSizeFormatter.formatExactBytes(b.sizeBytes)})")
                }
                return@launch
            }
            val equal = hasher.compareBytes(Uri.parse(a.uri), Uri.parse(b.uri))
            _labState.update {
                it.copy(compareResult = if (equal) "IDENTICAL — Byte-for-byte match verified." else "DIFFERENT — Same size, contents differ.")
            }
        }
    }

    fun inspectArchiveUri(uri: Uri) {
        viewModelScope.launch {
            _labState.update { it.copy(archiveError = null, archiveResult = null) }
            archiveEngine.inspectArchive(uri)
                .onSuccess { res -> _labState.update { it.copy(archiveResult = res) } }
                .onFailure { err -> _labState.update { it.copy(archiveError = err.message ?: "Archive read failed") } }
        }
    }

    fun createZipAtUri(destUri: Uri) {
        val targets = _labState.value.renameTargets.ifEmpty {
            _explorerState.value.items.filter { it.id in _explorerState.value.selectedIds }
        }
        if (targets.isEmpty()) {
            _labState.update { it.copy(statusMessage = "Select files in Explorer first to archive them.") }
            return
        }
        viewModelScope.launch {
            archiveEngine.createZipAtDestination(targets.map { Uri.parse(it.uri) to it.displayName }, destUri)
                .onSuccess { count -> _labState.update { it.copy(statusMessage = "Created ZIP with $count file(s)") } }
                .onFailure { err -> _labState.update { it.copy(statusMessage = "ZIP failed: ${err.message}") } }
        }
    }

    fun applyBatchRename(options: BatchRenameOptions) {
        val targets = _labState.value.renameTargets
        val plan = BatchRenamePlanner.plan(targets.map { it.uri to it.displayName }, options)
        if (plan.any { !it.isValid }) return
        viewModelScope.launch {
            var ok = 0
            plan.filter { it.isChanged }.forEach { item ->
                val node = targets.firstOrNull { it.uri == item.uri } ?: return@forEach
                if (fileOperations.renameNode(node, item.newName).isSuccess) ok++
            }
            _labState.update { it.copy(statusMessage = "Renamed $ok file(s)") }
            reloadCurrentExplorerLocation()
        }
    }

    fun exportReport(destUri: Uri, asJson: Boolean) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                val snap = database.scanSnapshotDao().getLatestCompleted()
                val folders = snap?.let { database.folderRollupDao().getLargestFolders(it.id, 100) }.orEmpty()
                val files = snap?.let { database.fileIndexDao().getLargestFiles(it.id, 100) }.orEmpty()
                if (asJson) {
                    JSONObject().apply {
                        put("app", "VOID")
                        put("scanId", snap?.id ?: 0)
                        put("totalFiles", snap?.totalFiles ?: 0)
                        put("totalBytes", snap?.totalBytes ?: 0)
                        put("topFolders", JSONArray().apply {
                            folders.forEach { f ->
                                put(JSONObject().apply {
                                    put("name", f.folderName)
                                    put("bytes", f.totalBytes)
                                    put("files", f.fileCount)
                                })
                            }
                        })
                        put("topFiles", JSONArray().apply {
                            files.forEach { f ->
                                put(JSONObject().apply {
                                    put("name", f.name)
                                    put("ext", f.extension)
                                    put("bytes", f.sizeBytes)
                                })
                            }
                        })
                    }.toString(2)
                } else {
                    buildString {
                        appendLine("type,name,extension,size_bytes")
                        folders.forEach { f -> appendLine("folder,\"${f.folderName.replace("\"", "\"\"")}\",,${f.totalBytes}") }
                        files.forEach { f -> appendLine("file,\"${f.name.replace("\"", "\"\"")}\",${f.extension},${f.sizeBytes}") }
                    }
                }
            }
            storageRepository.writeExportText(destUri, content)
                .onSuccess { _labState.update { it.copy(statusMessage = "Report exported successfully") } }
                .onFailure { err -> _labState.update { it.copy(statusMessage = "Export failed: ${err.message}") } }
        }
    }

    fun getShareIntent(nodes: List<VoidFileNode>): Intent? {
        if (nodes.isEmpty()) return null
        return if (nodes.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = nodes.first().mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, Uri.parse(nodes.first().uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList(nodes.map { Uri.parse(it.uri) })
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun FileIndexEntity.toNode(): VoidFileNode = VoidFileNode(
        id = uri,
        uri = uri,
        displayName = name,
        parentUri = parentUri,
        isDirectory = isDir,
        mimeType = mime,
        extension = extension,
        sizeBytes = sizeBytes,
        lastModifiedMs = lastModified,
        source = if (uri.contains("media/")) VoidFileSource.MEDIA_STORE else VoidFileSource.SAF,
        flags = VoidFileFlags(readable = true, writable = true, deletable = true, renamable = true),
        relativePath = parentUri
    )
}
