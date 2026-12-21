package com.voidexplorer.app.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "scan_snapshots")
data class ScanSnapshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAt: Long,
    val completedAt: Long?,
    val status: String, // RUNNING, COMPLETED, CANCELLED, FAILED
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
    val excludedCount: Int = 0,
    val errorCount: Int = 0,
    val rootSummary: String = ""
)

@Entity(
    tableName = "file_index",
    primaryKeys = ["scanId", "uri"],
    indices = [
        Index("sizeBytes"),
        Index("extension"),
        Index("parentUri"),
        Index("lastModified"),
        Index("scanId")
    ]
)
data class FileIndexEntity(
    val uri: String,
    val scanId: Long,
    val name: String,
    val parentUri: String,
    val isDir: Boolean,
    val extension: String,
    val mime: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val partialHash: String? = null,
    val fullHash: String? = null
)

@Entity(
    tableName = "folder_rollups",
    primaryKeys = ["scanId", "folderUri"],
    indices = [
        Index("scanId"),
        Index("totalBytes")
    ]
)
data class FolderRollupEntity(
    val scanId: Long,
    val folderUri: String,
    val folderName: String = "",
    val totalBytes: Long,
    val fileCount: Int,
    val directFileCount: Int,
    val oldestModified: Long = 0L,
    val newestModified: Long = 0L
)

@Entity(tableName = "favourites")
data class FavouriteEntity(
    @PrimaryKey
    val uri: String,
    val label: String,
    val orderIndex: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exclusions")
data class ExclusionEntity(
    @PrimaryKey
    val uri: String,
    val label: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey
    val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_access")
data class RecentAccessEntity(
    @PrimaryKey
    val uri: String,
    val name: String,
    val mime: String,
    val sizeBytes: Long = 0L,
    val accessedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scan_logs",
    indices = [Index("scanId")]
)
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val scanId: Long,
    val level: String, // INFO, WARN, ERROR
    val targetLabel: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)
