package com.voidexplorer.app.core.model

import androidx.compose.runtime.Immutable

enum class VoidFileSource {
    SAF,
    MEDIA_STORE,
    APP_PRIVATE,
    ARCHIVE
}

@Immutable
data class VoidFileFlags(
    val readable: Boolean = true,
    val writable: Boolean = false,
    val deletable: Boolean = false,
    val renamable: Boolean = false,
    val supportsMove: Boolean = false
)

enum class VoidFileCategory(val label: String, val queryToken: String) {
    ALL("All", ""),
    IMAGES("Images", "image"),
    VIDEOS("Videos", "video"),
    AUDIO("Audio", "audio"),
    DOCUMENTS("Documents", "doc"),
    ARCHIVES("Archives", "archive"),
    APKS("APKs", "apk"),
    DOWNLOADS("Downloads", "download"),
    OTHER("Other", "other")
}

@Immutable
data class VoidFileNode(
    val id: String,
    val uri: String,
    val displayName: String,
    val parentUri: String?,
    val isDirectory: Boolean,
    val mimeType: String,
    val extension: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val source: VoidFileSource,
    val flags: VoidFileFlags = VoidFileFlags(),
    val childCount: Int? = null,
    val relativePath: String? = null
)

enum class SortField(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date Modified"),
    EXTENSION("Extension")
}

enum class SortDirection {
    ASC,
    DESC
}

enum class ExplorerViewMode(val label: String) {
    LIST("List"),
    COMPACT("Compact"),
    GRID("Grid")
}

enum class ConflictResolution {
    KEEP_BOTH,
    REPLACE,
    SKIP
}

@Immutable
data class StorageRoot(
    val id: String,
    val uri: String,
    val label: String,
    val subtitle: String,
    val source: VoidFileSource,
    val isRemovable: Boolean = false,
    val isPersistedSaf: Boolean = false,
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L
)

@Immutable
data class SystemStorageInfo(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}
