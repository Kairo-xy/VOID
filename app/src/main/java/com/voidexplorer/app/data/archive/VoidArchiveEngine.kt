package com.voidexplorer.app.data.archive

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.voidexplorer.app.core.util.FileNameValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.FileOutputStream

data class ArchiveEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val compressedSize: Long,
    val isEncrypted: Boolean,
    val lastModifiedMs: Long
)

data class ArchiveInspectionResult(
    val entryCount: Int,
    val totalUncompressedBytes: Long,
    val isEncrypted: Boolean,
    val isValid: Boolean,
    val entries: List<ArchiveEntryInfo>
)

/**
 * Pure-Java zip4j archive engine supporting standard and password-protected ZIPs.
 * Copies content:// URIs to a bounded staging file in app cache for random-access central directory reading.
 */
class VoidArchiveEngine(private val context: Context) {

    private suspend fun stageInputZip(zipUri: Uri): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "archive_stage").apply { mkdirs() }
        val staged = File(dir, "inspect_${System.currentTimeMillis()}.zip")
        context.contentResolver.openInputStream(zipUri)?.use { input ->
            FileOutputStream(staged).use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                }
                output.flush()
            }
        } ?: throw IllegalStateException("Unable to open archive URI")
        staged
    }

    suspend fun inspectArchive(zipUri: Uri, password: String? = null): Result<ArchiveInspectionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val staged = stageInputZip(zipUri)
                try {
                    val zf = if (!password.isNullOrEmpty()) ZipFile(staged, password.toCharArray()) else ZipFile(staged)
                    val isValid = zf.isValidZipFile
                    val headers = zf.fileHeaders
                    val entries = headers.map { h ->
                        ArchiveEntryInfo(
                            name = h.fileName,
                            isDirectory = h.isDirectory,
                            uncompressedSize = h.uncompressedSize.coerceAtLeast(0L),
                            compressedSize = h.compressedSize.coerceAtLeast(0L),
                            isEncrypted = h.isEncrypted,
                            lastModifiedMs = h.lastModifiedTimeEpoch
                        )
                    }
                    ArchiveInspectionResult(
                        entryCount = entries.size,
                        totalUncompressedBytes = entries.sumOf { it.uncompressedSize },
                        isEncrypted = entries.any { it.isEncrypted },
                        isValid = isValid,
                        entries = entries.sortedWith(compareByDescending<ArchiveEntryInfo> { it.isDirectory }.thenBy { it.name.lowercase() })
                    )
                } finally {
                    staged.delete()
                }
            }
        }

    suspend fun extractToSafDirectory(
        zipUri: Uri,
        destTreeUri: Uri,
        destParentDocUri: Uri,
        selectedEntries: Set<String>? = null,
        password: String? = null,
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val staged = stageInputZip(zipUri)
            val tempExtractDir = File(context.cacheDir, "extract_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val zf = if (!password.isNullOrEmpty()) ZipFile(staged, password.toCharArray()) else ZipFile(staged)
                val headers = zf.fileHeaders.filter { !it.isDirectory }.filter {
                    selectedEntries == null || it.fileName in selectedEntries
                }
                val resolver = context.contentResolver
                val existingNames = mutableSetOf<String>()
                var extracted = 0

                headers.forEachIndexed { idx, header ->
                    currentCoroutineContext().ensureActive()
                    val safeFileName = FileNameValidator.resolveKeepBothName(
                        FileNameValidator.sanitize(header.fileName.substringAfterLast('/')),
                        existingNames
                    )
                    existingNames.add(safeFileName)
                    onProgress(idx + 1, headers.size, safeFileName)

                    val targetDocUri = DocumentsContract.createDocument(
                        resolver,
                        destParentDocUri,
                        "application/octet-stream",
                        safeFileName
                    ) ?: return@forEachIndexed

                    zf.getInputStream(header).use { zis ->
                        resolver.openOutputStream(targetDocUri, "w")?.use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = zis.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                            }
                            out.flush()
                        }
                    }
                    extracted++
                }
                extracted
            } finally {
                staged.delete()
                tempExtractDir.deleteRecursively()
            }
        }
    }

    suspend fun createZipAtDestination(
        sourceUris: List<Pair<Uri, String>>,
        destinationZipUri: Uri,
        password: String? = null,
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val stageDir = File(context.cacheDir, "zip_create_${System.currentTimeMillis()}").apply { mkdirs() }
            val outZipFile = File(context.cacheDir, "created_${System.currentTimeMillis()}.zip")
            try {
                val zf = if (!password.isNullOrEmpty()) ZipFile(outZipFile, password.toCharArray()) else ZipFile(outZipFile)
                val usedNames = mutableSetOf<String>()
                val params = ZipParameters().apply {
                    if (!password.isNullOrEmpty()) {
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                    }
                }
                sourceUris.forEachIndexed { idx, (uri, rawName) ->
                    currentCoroutineContext().ensureActive()
                    val safeName = FileNameValidator.resolveKeepBothName(FileNameValidator.sanitize(rawName), usedNames)
                    usedNames.add(safeName)
                    onProgress(idx + 1, sourceUris.size, safeName)

                    val tempFile = File(stageDir, safeName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tempFile).use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                            }
                            out.flush()
                        }
                    } ?: return@forEachIndexed
                    zf.addFile(tempFile, params)
                    tempFile.delete()
                }

                // Stream created zip to user-chosen SAF destination
                context.contentResolver.openOutputStream(destinationZipUri, "wt")?.use { out ->
                    outZipFile.inputStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                        out.flush()
                    }
                } ?: throw IllegalStateException("Cannot open destination ZIP for writing")
                usedNames.size
            } finally {
                stageDir.deleteRecursively()
                outZipFile.delete()
            }
        }
    }
}
