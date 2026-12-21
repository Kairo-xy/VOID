package com.voidexplorer.app.data.scanner

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.data.local.db.FileIndexEntity
import com.voidexplorer.app.data.local.db.FolderRollupEntity
import com.voidexplorer.app.data.local.db.ScanLogEntity
import com.voidexplorer.app.data.local.db.ScanSnapshotEntity
import com.voidexplorer.app.data.local.db.VoidDatabase
import com.voidexplorer.app.data.storage.StorageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import kotlin.coroutines.coroutineContext

enum class ScanStateStatus {
    IDLE,
    SCANNING,
    COMPLETED,
    CANCELLED,
    FAILED
}

data class ScanProgress(
    val status: ScanStateStatus = ScanStateStatus.IDLE,
    val scanId: Long? = null,
    val filesScanned: Int = 0,
    val foldersScanned: Int = 0,
    val bytesIndexed: Long = 0L,
    val excludedCount: Int = 0,
    val errorCount: Int = 0,
    val currentFolder: String = "",
    val message: String = ""
)

/**
 * Incremental coroutine storage scanner with:
 * - Bounded concurrency (Dispatchers.IO.limitedParallelism(4))
 * - Visited-ID cycle guard
 * - Exclusion list support
 * - Transparent error logging for restricted/inaccessible folders
 * - Batched Room writes for mid-range eMMC performance
 */
class VoidScannerEngine(
    private val context: Context,
    private val database: VoidDatabase,
    private val storageRepository: StorageRepository
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scanDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val scope = CoroutineScope(SupervisorJob() + scanDispatcher)
    private var activeJob: Job? = null

    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    fun cancelScan() {
        activeJob?.cancel()
    }

    fun startScan(onFinished: () -> Unit = {}) {
        if (activeJob?.isActive == true) return
        activeJob = scope.launch {
            runScanInternal(onFinished)
        }
    }

    private suspend fun runScanInternal(onFinished: () -> Unit) = withContext(scanDispatcher) {
        val startedAt = System.currentTimeMillis()
        val exclusions = database.exclusionDao().getAllUris().toSet()
        val safRoots = storageRepository.getPersistedSafRoots()
        val rootSummary = if (safRoots.isNotEmpty()) {
            safRoots.joinToString(", ") { it.label }
        } else {
            "MediaStore Library"
        }

        val scanId = database.scanSnapshotDao().insert(
            ScanSnapshotEntity(
                startedAt = startedAt,
                completedAt = null,
                status = "RUNNING",
                rootSummary = rootSummary
            )
        )

        _progress.value = ScanProgress(
            status = ScanStateStatus.SCANNING,
            scanId = scanId,
            currentFolder = "Initializing scan…"
        )

        var filesScanned = 0
        var foldersScanned = 0
        var bytesIndexed = 0L
        var excludedCount = 0
        var errorCount = 0

        val visited = HashSet<String>(1024)
        val fileBatch = ArrayList<FileIndexEntity>(256)
        val logs = ArrayList<ScanLogEntity>(64)

        // folderUri -> mutable accumulator
        data class FolderAcc(
            val uri: String,
            val name: String,
            val parentUri: String?,
            var directBytes: Long = 0L,
            var directFiles: Int = 0,
            var oldestMod: Long = 0L,
            var newestMod: Long = 0L
        )
        val folderAccs = LinkedHashMap<String, FolderAcc>()

        suspend fun flushFiles() {
            if (fileBatch.isNotEmpty()) {
                database.fileIndexDao().insertAll(fileBatch.toList())
                fileBatch.clear()
            }
        }

        try {
            if (safRoots.isNotEmpty()) {
                // Traverse persisted SAF trees via fast DocumentsContract batch cursors
                for (root in safRoots) {
                    coroutineContext.ensureActive()
                    val treeUri = Uri.parse(root.uri)
                    val rootDocUri = storageRepository.toDocumentUriFromTree(treeUri)
                    val queue = ArrayDeque<Triple<Uri, String, String?>>()
                    queue.add(Triple(rootDocUri, root.label, null))

                    while (queue.isNotEmpty()) {
                        coroutineContext.ensureActive()
                        val (dirUri, dirName, parentUri) = queue.removeFirst()
                        val dirKey = dirUri.toString()
                        if (!visited.add(dirKey)) continue
                        if (dirKey in exclusions || root.uri in exclusions) {
                            excludedCount++
                            logs.add(ScanLogEntity(scanId = scanId, level = "INFO", targetLabel = dirName, message = "Excluded by user"))
                            continue
                        }
                        val docId = runCatching { DocumentsContract.getDocumentId(dirUri) }.getOrDefault(dirName)
                        if (storageRepository.isRestrictedAndroidPath(docId)) {
                            excludedCount++
                            logs.add(
                                ScanLogEntity(
                                    scanId = scanId,
                                    level = "WARN",
                                    targetLabel = dirName,
                                    message = "Restricted by Android Scoped Storage"
                                )
                            )
                            continue
                        }

                        foldersScanned++
                        val acc = folderAccs.getOrPut(dirKey) {
                            FolderAcc(uri = dirKey, name = dirName, parentUri = parentUri)
                        }

                        _progress.value = ScanProgress(
                            status = ScanStateStatus.SCANNING,
                            scanId = scanId,
                            filesScanned = filesScanned,
                            foldersScanned = foldersScanned,
                            bytesIndexed = bytesIndexed,
                            excludedCount = excludedCount,
                            errorCount = errorCount,
                            currentFolder = dirName
                        )

                        val listResult = storageRepository.listSafChildren(treeUri, dirUri, showHidden = true)
                        if (listResult.isFailure) {
                            errorCount++
                            logs.add(
                                ScanLogEntity(
                                    scanId = scanId,
                                    level = "ERROR",
                                    targetLabel = dirName,
                                    message = listResult.exceptionOrNull()?.message ?: "Inaccessible directory"
                                )
                            )
                            continue
                        }

                        for (node in listResult.getOrDefault(emptyList())) {
                            if (node.isDirectory) {
                                queue.add(Triple(Uri.parse(node.uri), node.displayName, dirKey))
                                fileBatch.add(
                                    FileIndexEntity(
                                        uri = node.uri,
                                        scanId = scanId,
                                        name = node.displayName,
                                        parentUri = dirKey,
                                        isDir = true,
                                        extension = "",
                                        mime = node.mimeType,
                                        sizeBytes = 0L,
                                        lastModified = node.lastModifiedMs
                                    )
                                )
                            } else {
                                filesScanned++
                                bytesIndexed += node.sizeBytes
                                acc.directBytes += node.sizeBytes
                                acc.directFiles++
                                if (node.lastModifiedMs > 0L) {
                                    if (acc.oldestMod == 0L || node.lastModifiedMs < acc.oldestMod) {
                                        acc.oldestMod = node.lastModifiedMs
                                    }
                                    if (node.lastModifiedMs > acc.newestMod) {
                                        acc.newestMod = node.lastModifiedMs
                                    }
                                }
                                fileBatch.add(
                                    FileIndexEntity(
                                        uri = node.uri,
                                        scanId = scanId,
                                        name = node.displayName,
                                        parentUri = dirKey,
                                        isDir = false,
                                        extension = node.extension,
                                        mime = node.mimeType,
                                        sizeBytes = node.sizeBytes,
                                        lastModified = node.lastModifiedMs
                                    )
                                )
                            }
                            if (fileBatch.size >= 250) flushFiles()
                        }
                    }
                }
            } else if (storageRepository.hasMediaReadPermission()) {
                // Fast MediaStore fallback when user hasn't picked a SAF root yet
                _progress.value = _progress.value.copy(currentFolder = "Indexing MediaStore library…")
                val nodes = storageRepository.queryMediaStoreCategory(VoidFileCategory.ALL, showHidden = false, limit = 5000)
                for (node in nodes) {
                    coroutineContext.ensureActive()
                    val folderKey = node.relativePath?.trimEnd('/')?.ifBlank { "MediaStore" } ?: "MediaStore"
                    val acc = folderAccs.getOrPut(folderKey) {
                        FolderAcc(uri = folderKey, name = folderKey.substringAfterLast('/'), parentUri = null)
                    }
                    filesScanned++
                    bytesIndexed += node.sizeBytes
                    acc.directBytes += node.sizeBytes
                    acc.directFiles++
                    if (node.lastModifiedMs > 0L) {
                        if (acc.oldestMod == 0L || node.lastModifiedMs < acc.oldestMod) acc.oldestMod = node.lastModifiedMs
                        if (node.lastModifiedMs > acc.newestMod) acc.newestMod = node.lastModifiedMs
                    }
                    fileBatch.add(
                        FileIndexEntity(
                            uri = node.uri,
                            scanId = scanId,
                            name = node.displayName,
                            parentUri = folderKey,
                            isDir = false,
                            extension = node.extension,
                            mime = node.mimeType,
                            sizeBytes = node.sizeBytes,
                            lastModified = node.lastModifiedMs
                        )
                    )
                    if (fileBatch.size >= 250) flushFiles()
                }
                foldersScanned = folderAccs.size
            } else {
                logs.add(
                    ScanLogEntity(
                        scanId = scanId,
                        level = "WARN",
                        targetLabel = "Permissions",
                        message = "No SAF folder granted and no media permission available."
                    )
                )
            }

            flushFiles()

            // Roll up folder totals upward to ancestors
            val totalBytesMap = HashMap<String, Long>(folderAccs.size)
            val totalFilesMap = HashMap<String, Int>(folderAccs.size)
            val oldestMap = HashMap<String, Long>(folderAccs.size)
            val newestMap = HashMap<String, Long>(folderAccs.size)

            for (acc in folderAccs.values) {
                var cur: String? = acc.uri
                var guard = 0
                while (cur != null && guard < 64) {
                    totalBytesMap[cur] = (totalBytesMap[cur] ?: 0L) + acc.directBytes
                    totalFilesMap[cur] = (totalFilesMap[cur] ?: 0) + acc.directFiles
                    if (acc.oldestMod > 0L) {
                        val existingOld = oldestMap[cur] ?: 0L
                        if (existingOld == 0L || acc.oldestMod < existingOld) oldestMap[cur] = acc.oldestMod
                    }
                    if (acc.newestMod > 0L) {
                        val existingNew = newestMap[cur] ?: 0L
                        if (acc.newestMod > existingNew) newestMap[cur] = acc.newestMod
                    }
                    cur = folderAccs[cur]?.parentUri
                    guard++
                }
            }

            val rollups = folderAccs.values.map { acc ->
                FolderRollupEntity(
                    scanId = scanId,
                    folderUri = acc.uri,
                    folderName = acc.name,
                    totalBytes = totalBytesMap[acc.uri] ?: acc.directBytes,
                    fileCount = totalFilesMap[acc.uri] ?: acc.directFiles,
                    directFileCount = acc.directFiles,
                    oldestModified = oldestMap[acc.uri] ?: acc.oldestMod,
                    newestModified = newestMap[acc.uri] ?: acc.newestMod
                )
            }
            if (rollups.isNotEmpty()) {
                database.folderRollupDao().insertAll(rollups)
            }
            if (logs.isNotEmpty()) {
                database.scanLogDao().insertAll(logs)
            }

            val completedAt = System.currentTimeMillis()
            database.scanSnapshotDao().updateProgress(
                id = scanId,
                completedAt = completedAt,
                status = "COMPLETED",
                totalFiles = filesScanned,
                totalBytes = bytesIndexed,
                excludedCount = excludedCount,
                errorCount = errorCount
            )
            database.scanSnapshotDao().pruneOld(keepCount = 10)
            database.fileIndexDao().deleteOrphaned()
            database.folderRollupDao().deleteOrphaned()
            database.scanLogDao().deleteOrphaned()

            _progress.value = ScanProgress(
                status = ScanStateStatus.COMPLETED,
                scanId = scanId,
                filesScanned = filesScanned,
                foldersScanned = foldersScanned,
                bytesIndexed = bytesIndexed,
                excludedCount = excludedCount,
                errorCount = errorCount,
                currentFolder = "Scan complete"
            )
            onFinished()
        } catch (_: CancellationException) {
            flushFiles()
            database.scanSnapshotDao().updateProgress(
                id = scanId,
                completedAt = System.currentTimeMillis(),
                status = "CANCELLED",
                totalFiles = filesScanned,
                totalBytes = bytesIndexed,
                excludedCount = excludedCount,
                errorCount = errorCount
            )
            _progress.value = _progress.value.copy(
                status = ScanStateStatus.CANCELLED,
                currentFolder = "Scan cancelled"
            )
        } catch (t: Throwable) {
            database.scanSnapshotDao().updateProgress(
                id = scanId,
                completedAt = System.currentTimeMillis(),
                status = "FAILED",
                totalFiles = filesScanned,
                totalBytes = bytesIndexed,
                excludedCount = excludedCount,
                errorCount = errorCount + 1
            )
            _progress.value = _progress.value.copy(
                status = ScanStateStatus.FAILED,
                message = t.message ?: "Scan failed"
            )
        }
    }
}
