package com.voidexplorer.app.data.storage

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.voidexplorer.app.core.model.StorageRoot
import com.voidexplorer.app.core.model.SystemStorageInfo
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileFlags
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.local.db.VoidDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class StorageRepository(
    private val context: Context,
    private val database: VoidDatabase
) {
    private val resolver: ContentResolver = context.contentResolver

    fun getSystemStorageInfo(): SystemStorageInfo {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            SystemStorageInfo(totalBytes = total, usedBytes = used, freeBytes = free)
        }.getOrDefault(SystemStorageInfo(0L, 0L, 0L))
    }

    fun hasMediaReadPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredMediaPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun persistSafTreePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            resolver.takePersistableUriPermission(treeUri, flags)
        }.onFailure {
            runCatching {
                resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun releaseSafTreePermission(treeUri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            resolver.releasePersistableUriPermission(treeUri, flags)
        }
    }

    fun getPersistedSafRoots(): List<StorageRoot> {
        val systemInfo = getSystemStorageInfo()
        return resolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { perm ->
                val uri = perm.uri
                val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull().orEmpty()
                val label = when {
                    docId == "primary:" -> "Internal Storage"
                    docId.startsWith("primary:") -> docId.removePrefix("primary:").substringAfterLast('/').ifBlank { "Folder" }
                    docId.contains(":") -> {
                        val vol = docId.substringBefore(":")
                        val sub = docId.substringAfter(":").substringAfterLast('/')
                        if (sub.isNotBlank()) sub else "External ($vol)"
                    }
                    else -> uri.lastPathSegment?.substringAfterLast(':') ?: "Authorized Folder"
                }
                val isRemovable = docId.contains(":") && !docId.startsWith("primary:")
                StorageRoot(
                    id = uri.toString(),
                    uri = uri.toString(),
                    label = label,
                    subtitle = if (perm.isWritePermission) "SAF Read/Write" else "SAF Read-only",
                    source = VoidFileSource.SAF,
                    isRemovable = isRemovable,
                    isPersistedSaf = true,
                    totalBytes = if (!isRemovable) systemInfo.totalBytes else 0L,
                    freeBytes = if (!isRemovable) systemInfo.freeBytes else 0L
                )
            }
    }

    fun getAllAvailableRoots(): List<StorageRoot> {
        val roots = mutableListOf<StorageRoot>()
        roots.addAll(getPersistedSafRoots())
        val systemInfo = getSystemStorageInfo()
        roots.add(
            StorageRoot(
                id = "mediastore://all",
                uri = "mediastore://all",
                label = "MediaStore Library",
                subtitle = if (hasMediaReadPermission()) "Indexed photos, video, audio & files" else "Permission needed",
                source = VoidFileSource.MEDIA_STORE,
                totalBytes = systemInfo.totalBytes,
                freeBytes = systemInfo.freeBytes
            )
        )
        return roots
    }

    /**
     * Converts a tree URI into its root document URI so child queries work consistently.
     */
    fun toDocumentUriFromTree(treeUri: Uri): Uri {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        }.getOrDefault(treeUri)
    }

    fun isRestrictedAndroidPath(nameOrDocId: String): Boolean {
        val normalized = nameOrDocId.replace('\\', '/').lowercase()
        return normalized.contains("android/data") || normalized.contains("android/obb")
    }

    /**
     * Fast batch cursor query via DocumentsContract (avoids slow per-file DocumentFile.listFiles()).
     */
    suspend fun listSafChildren(
        treeUri: Uri,
        parentDocUri: Uri,
        showHidden: Boolean = false
    ): Result<List<VoidFileNode>> = withContext(Dispatchers.IO) {
        runCatching {
            val parentDocId = DocumentsContract.getDocumentId(parentDocUri)
            if (isRestrictedAndroidPath(parentDocId)) {
                throw SecurityException("Android/data and Android/obb are restricted by Android Scoped Storage.")
            }
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_FLAGS
            )
            val nodes = mutableListOf<VoidFileNode>()
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_FLAGS)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx) ?: "Unnamed"
                    if (!showHidden && name.startsWith(".")) continue
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (isDir || cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    val modified = if (cursor.isNull(modIdx)) 0L else cursor.getLong(modIdx)
                    val docFlags = if (cursor.isNull(flagsIdx)) 0 else cursor.getInt(flagsIdx)
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    nodes.add(
                        VoidFileNode(
                            id = docUri.toString(),
                            uri = docUri.toString(),
                            displayName = name,
                            parentUri = parentDocUri.toString(),
                            isDirectory = isDir,
                            mimeType = mime,
                            extension = if (isDir) "" else FileSizeFormatter.extractExtension(name),
                            sizeBytes = size,
                            lastModifiedMs = modified,
                            source = VoidFileSource.SAF,
                            flags = VoidFileFlags(
                                readable = true,
                                writable = (docFlags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0 ||
                                    (docFlags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0,
                                deletable = (docFlags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0,
                                renamable = (docFlags and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0,
                                supportsMove = (docFlags and DocumentsContract.Document.FLAG_SUPPORTS_MOVE) != 0
                            ),
                            relativePath = docId
                        )
                    )
                }
            }
            nodes
        }
    }

    /**
     * Fast MediaStore query for category browsing and fallback search.
     */
    suspend fun queryMediaStoreCategory(
        category: VoidFileCategory,
        showHidden: Boolean = false,
        limit: Int = 500
    ): List<VoidFileNode> = withContext(Dispatchers.IO) {
        val collection: Uri = when (category) {
            VoidFileCategory.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            VoidFileCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            VoidFileCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            VoidFileCategory.DOWNLOADS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Files.getContentUri("external")
            }
            else -> MediaStore.Files.getContentUri("external")
        }

        val projectionList = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
        val projection = projectionList.toTypedArray()
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = mutableListOf<VoidFileNode>()

        runCatching {
            resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext() && results.size < limit) {
                    if (idIdx < 0 || nameIdx < 0) continue
                    val id = cursor.getLong(idIdx)
                    val name = cursor.getString(nameIdx) ?: continue
                    if (!showHidden && name.startsWith(".")) continue
                    val mime = cursor.safeString(mimeIdx) ?: "application/octet-stream"
                    val size = cursor.safeLong(sizeIdx).coerceAtLeast(0L)
                    val modSec = cursor.safeLong(modIdx)
                    val modMs = if (modSec > 0L) modSec * 1000L else 0L
                    val rel = if (relIdx >= 0) cursor.safeString(relIdx) else null
                    val ext = FileSizeFormatter.extractExtension(name)

                    if (category != VoidFileCategory.ALL &&
                        category != VoidFileCategory.IMAGES &&
                        category != VoidFileCategory.VIDEOS &&
                        category != VoidFileCategory.AUDIO &&
                        category != VoidFileCategory.DOWNLOADS
                    ) {
                        val classified = FileSizeFormatter.classifyCategory(ext, mime, rel)
                        if (classified != category) continue
                    }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    results.add(
                        VoidFileNode(
                            id = "ms:$id:$collection",
                            uri = contentUri.toString(),
                            displayName = name,
                            parentUri = rel ?: "mediastore://${category.name.lowercase()}",
                            isDirectory = false,
                            mimeType = mime,
                            extension = ext,
                            sizeBytes = size,
                            lastModifiedMs = modMs,
                            source = VoidFileSource.MEDIA_STORE,
                            flags = VoidFileFlags(
                                readable = true,
                                writable = true,
                                deletable = true,
                                renamable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                                supportsMove = false
                            ),
                            relativePath = rel
                        )
                    )
                }
            }
        }
        results
    }

    /**
     * Streaming head reader for plain text / code preview (reads at most maxChars).
     */
    suspend fun readTextHead(uri: Uri, maxChars: Int = 64_000): Result<Pair<String, Boolean>> =
        withContext(Dispatchers.IO) {
            runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                        val buffer = CharArray(8192)
                        val sb = StringBuilder()
                        var truncated = false
                        while (sb.length < maxChars) {
                            val toRead = minOf(buffer.size, maxChars - sb.length)
                            val read = reader.read(buffer, 0, toRead)
                            if (read <= 0) break
                            sb.append(buffer, 0, read)
                        }
                        if (reader.read() != -1) truncated = true
                        sb.toString() to truncated
                    }
                } ?: throw IllegalStateException("Unable to open input stream")
            }
        }

    suspend fun getFileMetadata(uri: Uri): VoidFileNode? = withContext(Dispatchers.IO) {
        runCatching {
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_FLAGS
            )
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@withContext null
                val name = cursor.safeString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME))
                    ?: uri.lastPathSegment ?: "Unknown"
                val mime = cursor.safeString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE))
                    ?: resolver.getType(uri) ?: "application/octet-stream"
                val size = cursor.safeLong(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE))
                val modified = cursor.safeLong(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED))
                val flagsInt = cursor.safeLong(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)).toInt()
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                VoidFileNode(
                    id = uri.toString(),
                    uri = uri.toString(),
                    displayName = name,
                    parentUri = null,
                    isDirectory = isDir,
                    mimeType = mime,
                    extension = if (isDir) "" else FileSizeFormatter.extractExtension(name),
                    sizeBytes = size,
                    lastModifiedMs = modified,
                    source = if (uri.toString().contains("media/")) VoidFileSource.MEDIA_STORE else VoidFileSource.SAF,
                    flags = VoidFileFlags(
                        readable = true,
                        writable = (flagsInt and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0,
                        deletable = (flagsInt and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0,
                        renamable = (flagsInt and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0,
                        supportsMove = (flagsInt and DocumentsContract.Document.FLAG_SUPPORTS_MOVE) != 0
                    )
                )
            }
        }.getOrNull()
    }

    suspend fun writeExportText(destinationUri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openOutputStream(destinationUri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not open destination for export")
        }
    }

    private fun Cursor.safeString(index: Int): String? =
        if (index >= 0 && !isNull(index)) getString(index) else null

    private fun Cursor.safeLong(index: Int): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else 0L
}
