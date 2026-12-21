package com.voidexplorer.app.data.ops

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.voidexplorer.app.core.model.ConflictResolution
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.core.util.FileNameValidator
import com.voidexplorer.app.data.local.db.VoidDatabase
import com.voidexplorer.app.data.storage.StorageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext

enum class FileOperationType(val label: String) {
    COPY("Copy"),
    MOVE("Move"),
    DELETE("Delete"),
    TRASH("Move to VOID Bin"),
    RENAME("Rename"),
    CREATE_FOLDER("Create Folder")
}

enum class FileOperationStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    PARTIAL_FAILURE,
    FAILED,
    CANCELLED
}

data class FileOperationTask(
    val id: String = UUID.randomUUID().toString(),
    val type: FileOperationType,
    val title: String,
    val status: FileOperationStatus = FileOperationStatus.QUEUED,
    val processedItems: Int = 0,
    val totalItems: Int = 0,
    val currentFile: String = "",
    val bytesCopied: Long = 0L,
    val totalBytes: Long = 0L,
    val failures: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class PendingConflict(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val destinationLabel: String,
    val onResolve: (ConflictResolution, applyToAll: Boolean) -> Unit
)

class VoidFileOperations(
    private val context: Context,
    private val database: VoidDatabase,
    private val storageRepository: StorageRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val _tasks = MutableStateFlow<List<FileOperationTask>>(emptyList())
    val tasks: StateFlow<List<FileOperationTask>> = _tasks.asStateFlow()

    val voidBinDir: File
        get() = File(context.filesDir, "void_bin").apply { mkdirs() }

    fun cancelTask(taskId: String) {
        activeJobs[taskId]?.cancel()
        updateTask(taskId) { it.copy(status = FileOperationStatus.CANCELLED, currentFile = "Cancelled") }
    }

    fun dismissCompleted() {
        _tasks.update { list ->
            list.filter { it.status == FileOperationStatus.QUEUED || it.status == FileOperationStatus.RUNNING }
        }
    }

    suspend fun createFolder(parentDocUri: Uri, rawName: String): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val validation = FileNameValidator.validate(rawName)
            if (validation is FileNameValidator.ValidationResult.Invalid) {
                throw IllegalArgumentException(validation.reason)
            }
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                rawName.trim()
            ) ?: throw IllegalStateException("Provider declined folder creation")
            created
        }
    }

    suspend fun renameNode(node: VoidFileNode, rawNewName: String): Result<VoidFileNode> = withContext(Dispatchers.IO) {
        runCatching {
            val validation = FileNameValidator.validate(rawNewName)
            if (validation is FileNameValidator.ValidationResult.Invalid) {
                throw IllegalArgumentException(validation.reason)
            }
            val cleanName = rawNewName.trim()
            val uri = Uri.parse(node.uri)
            when (node.source) {
                VoidFileSource.SAF -> {
                    val renamedUri = DocumentsContract.renameDocument(context.contentResolver, uri, cleanName)
                        ?: throw IllegalStateException("Provider could not rename this item")
                    node.copy(id = renamedUri.toString(), uri = renamedUri.toString(), displayName = cleanName)
                }
                VoidFileSource.MEDIA_STORE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = android.content.ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                        }
                        val updated = context.contentResolver.update(uri, values, null, null)
                        if (updated <= 0) throw IllegalStateException("MediaStore could not rename this file")
                        node.copy(displayName = cleanName)
                    } else {
                        throw UnsupportedOperationException("Renaming MediaStore items requires Android 10+")
                    }
                }
                else -> throw UnsupportedOperationException("Rename is not supported for this source")
            }
        }
    }

    fun enqueueDelete(
        nodes: List<VoidFileNode>,
        preferVoidBin: Boolean = false,
        onComplete: () -> Unit = {}
    ): String {
        val task = FileOperationTask(
            type = if (preferVoidBin) FileOperationType.TRASH else FileOperationType.DELETE,
            title = if (preferVoidBin) "Staging ${nodes.size} item(s) to VOID Bin" else "Deleting ${nodes.size} item(s)",
            totalItems = nodes.size,
            totalBytes = nodes.sumOf { it.sizeBytes }
        )
        enqueue(task) { taskId ->
            val failures = mutableListOf<String>()
            nodes.forEachIndexed { idx, node ->
                coroutineContext.ensureActive()
                updateTask(taskId) {
                    it.copy(
                        status = FileOperationStatus.RUNNING,
                        processedItems = idx,
                        currentFile = node.displayName
                    )
                }
                val result = if (preferVoidBin && !node.isDirectory && node.sizeBytes <= 100L * 1024L * 1024L) {
                    moveToVoidBin(node)
                } else {
                    deleteSingle(node)
                }
                if (result.isFailure) {
                    failures.add("${node.displayName}: ${result.exceptionOrNull()?.message ?: "Failed"}")
                } else {
                    database.fileIndexDao().deleteByUri(node.uri)
                    database.recentAccessDao().delete(node.uri)
                }
            }
            finalizeTask(taskId, nodes.size, failures)
            onComplete()
        }
        return task.id
    }

    private suspend fun moveToVoidBin(node: VoidFileNode): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = FileNameValidator.resolveKeepBothName(
                FileNameValidator.sanitize(node.displayName),
                voidBinDir.list()?.toSet().orEmpty()
            )
            val destFile = File(voidBinDir, safeName)
            context.contentResolver.openInputStream(Uri.parse(node.uri))?.use { input ->
                FileOutputStream(destFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                    }
                    out.flush()
                }
            } ?: throw IllegalStateException("Cannot read file to stage into VOID Bin")
            val deleted = deleteSingle(node)
            if (deleted.isFailure) {
                destFile.delete()
                throw deleted.exceptionOrNull() ?: IllegalStateException("Could not remove original after staging")
            }
        }
    }

    fun listVoidBinFiles(): List<File> {
        return voidBinDir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
    }

    fun clearVoidBin(): Int {
        var count = 0
        voidBinDir.listFiles()?.forEach { f ->
            if (f.delete()) count++
        }
        return count
    }

    private fun deleteSingle(node: VoidFileNode): Result<Unit> = runCatching {
        val uri = Uri.parse(node.uri)
        when (node.source) {
            VoidFileSource.SAF -> {
                val ok = DocumentsContract.deleteDocument(context.contentResolver, uri)
                if (!ok) throw IllegalStateException("Provider denied delete")
            }
            VoidFileSource.MEDIA_STORE -> {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows <= 0) throw IllegalStateException("MediaStore denied delete (may require system approval)")
            }
            else -> throw UnsupportedOperationException("Delete not supported for ${node.source}")
        }
    }

    fun enqueueCopyOrMove(
        nodes: List<VoidFileNode>,
        destTreeUri: Uri,
        destParentDocUri: Uri,
        isMove: Boolean,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onComplete: () -> Unit = {}
    ): String {
        val task = FileOperationTask(
            type = if (isMove) FileOperationType.MOVE else FileOperationType.COPY,
            title = "${if (isMove) "Moving" else "Copying"} ${nodes.size} item(s)",
            totalItems = nodes.size,
            totalBytes = nodes.sumOf { it.sizeBytes }
        )
        enqueue(task) { taskId ->
            val failures = mutableListOf<String>()
            val existingChildren = storageRepository.listSafChildren(destTreeUri, destParentDocUri, showHidden = true)
                .getOrDefault(emptyList())
            val existingMap = existingChildren.associateBy { it.displayName.lowercase() }.toMutableMap()
            var copiedTotal = 0L

            nodes.forEachIndexed { idx, node ->
                coroutineContext.ensureActive()
                updateTask(taskId) {
                    it.copy(
                        status = FileOperationStatus.RUNNING,
                        processedItems = idx,
                        currentFile = node.displayName
                    )
                }
                if (node.isDirectory) {
                    failures.add("${node.displayName}: Folder recursive copy requires choosing individual files in this version.")
                    return@forEachIndexed
                }

                val res = runCatching {
                    val lower = node.displayName.lowercase()
                    val existing = existingMap[lower]
                    val finalName = when {
                        existing == null -> node.displayName
                        conflictResolution == ConflictResolution.SKIP -> return@runCatching
                        conflictResolution == ConflictResolution.REPLACE -> {
                            runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(existing.uri)) }
                            node.displayName
                        }
                        else -> FileNameValidator.resolveKeepBothName(node.displayName, existingMap.keys)
                    }

                    val targetDoc = DocumentsContract.createDocument(
                        context.contentResolver,
                        destParentDocUri,
                        node.mimeType.ifBlank { "application/octet-stream" },
                        finalName
                    ) ?: throw IllegalStateException("Could not create destination file")

                    context.contentResolver.openInputStream(Uri.parse(node.uri))?.use { input ->
                        context.contentResolver.openOutputStream(targetDoc, "w")?.use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                copiedTotal += read
                                updateTask(taskId) { it.copy(bytesCopied = copiedTotal) }
                            }
                            output.flush()
                        } ?: throw IllegalStateException("Could not open destination output stream")
                    } ?: throw IllegalStateException("Could not open source input stream")

                    existingMap[finalName.lowercase()] = node.copy(uri = targetDoc.toString(), displayName = finalName)

                    if (isMove) {
                        deleteSingle(node).getOrThrow()
                        database.fileIndexDao().deleteByUri(node.uri)
                    }
                }

                if (res.isFailure) {
                    failures.add("${node.displayName}: ${res.exceptionOrNull()?.message ?: "Failed"}")
                }
            }

            finalizeTask(taskId, nodes.size, failures)
            onComplete()
        }
        return task.id
    }

    private fun enqueue(task: FileOperationTask, block: suspend (String) -> Unit) {
        _tasks.update { listOf(task) + it.take(19) }
        val job = scope.launch {
            try {
                block(task.id)
            } catch (_: CancellationException) {
                updateTask(task.id) { it.copy(status = FileOperationStatus.CANCELLED, currentFile = "Cancelled") }
            } catch (t: Throwable) {
                updateTask(task.id) {
                    it.copy(
                        status = FileOperationStatus.FAILED,
                        failures = it.failures + (t.message ?: "Unexpected error")
                    )
                }
            } finally {
                activeJobs.remove(task.id)
            }
        }
        activeJobs[task.id] = job
    }

    private fun finalizeTask(taskId: String, total: Int, failures: List<String>) {
        val status = when {
            failures.isEmpty() -> FileOperationStatus.COMPLETED
            failures.size < total -> FileOperationStatus.PARTIAL_FAILURE
            else -> FileOperationStatus.FAILED
        }
        updateTask(taskId) {
            it.copy(
                status = status,
                processedItems = total,
                currentFile = if (failures.isEmpty()) "Done" else "${failures.size} failed",
                failures = failures
            )
        }
    }

    private fun updateTask(taskId: String, transform: (FileOperationTask) -> FileOperationTask) {
        _tasks.update { list ->
            list.map { if (it.id == taskId) transform(it) else it }
        }
    }
}
