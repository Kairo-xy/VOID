package com.voidexplorer.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class ExtensionStat(
    val extension: String,
    val totalBytes: Long,
    val fileCount: Int
)

@Dao
interface ScanSnapshotDao {
    @Insert
    suspend fun insert(snapshot: ScanSnapshotEntity): Long

    @Query(
        """
        UPDATE scan_snapshots
        SET completedAt = :completedAt,
            status = :status,
            totalFiles = :totalFiles,
            totalBytes = :totalBytes,
            excludedCount = :excludedCount,
            errorCount = :errorCount
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        completedAt: Long?,
        status: String,
        totalFiles: Int,
        totalBytes: Long,
        excludedCount: Int,
        errorCount: Int
    )

    @Query("SELECT * FROM scan_snapshots ORDER BY id DESC")
    fun observeAll(): Flow<List<ScanSnapshotEntity>>

    @Query("SELECT * FROM scan_snapshots WHERE status = 'COMPLETED' ORDER BY id DESC LIMIT 2")
    fun observeLatestTwoCompleted(): Flow<List<ScanSnapshotEntity>>

    @Query("SELECT * FROM scan_snapshots WHERE status = 'COMPLETED' ORDER BY id DESC LIMIT 1")
    suspend fun getLatestCompleted(): ScanSnapshotEntity?

    @Query("SELECT * FROM scan_snapshots ORDER BY id DESC LIMIT 1")
    suspend fun getLatest(): ScanSnapshotEntity?

    @Query("SELECT * FROM scan_snapshots WHERE id = :id")
    suspend fun getById(id: Long): ScanSnapshotEntity?

    @Query("DELETE FROM scan_snapshots WHERE id NOT IN (SELECT id FROM scan_snapshots ORDER BY id DESC LIMIT :keepCount)")
    suspend fun pruneOld(keepCount: Int = 10)
}

@Dao
interface FileIndexDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FileIndexEntity>)

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 ORDER BY sizeBytes DESC LIMIT :limit")
    suspend fun getLargestFiles(scanId: Long, limit: Int = 100): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 AND sizeBytes >= :minBytes ORDER BY sizeBytes DESC")
    suspend fun getFilesLargerThan(scanId: Long, minBytes: Long): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 AND sizeBytes > 0 ORDER BY sizeBytes DESC")
    suspend fun getAllNonEmptyFiles(scanId: Long): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 ORDER BY lastModified DESC LIMIT :limit")
    suspend fun getRecentFiles(scanId: Long, limit: Int = 50): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 1")
    suspend fun getAllDirectories(scanId: Long): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND parentUri = :parentUri ORDER BY isDir DESC, name ASC")
    suspend fun getChildren(scanId: Long, parentUri: String): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 AND extension IN (:extensions) ORDER BY sizeBytes DESC")
    suspend fun getFilesByExtensions(scanId: Long, extensions: List<String>): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 AND lastModified > 0 AND lastModified < :cutoffMs ORDER BY lastModified ASC")
    suspend fun getFilesOlderThan(scanId: Long, cutoffMs: Long): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 AND LOWER(name) LIKE '%' || LOWER(:keyword) || '%' ORDER BY sizeBytes DESC LIMIT :limit")
    suspend fun searchByName(scanId: Long, keyword: String, limit: Int = 250): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE scanId = :scanId AND isDir = 0 ORDER BY sizeBytes DESC LIMIT :limit")
    suspend fun getAllFilesLimited(scanId: Long, limit: Int = 1000): List<FileIndexEntity>

    @Query(
        """
        SELECT COALESCE(NULLIF(extension, ''), '(none)') AS extension,
               SUM(sizeBytes) AS totalBytes,
               COUNT(*) AS fileCount
        FROM file_index
        WHERE scanId = :scanId AND isDir = 0
        GROUP BY COALESCE(NULLIF(extension, ''), '(none)')
        ORDER BY totalBytes DESC
        """
    )
    suspend fun getExtensionStats(scanId: Long): List<ExtensionStat>

    @Query("UPDATE file_index SET partialHash = :partialHash WHERE scanId = :scanId AND uri = :uri")
    suspend fun updatePartialHash(scanId: Long, uri: String, partialHash: String)

    @Query("UPDATE file_index SET fullHash = :fullHash WHERE scanId = :scanId AND uri = :uri")
    suspend fun updateFullHash(scanId: Long, uri: String, fullHash: String)

    @Query("DELETE FROM file_index WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM file_index WHERE scanId NOT IN (SELECT id FROM scan_snapshots)")
    suspend fun deleteOrphaned()
}

@Dao
interface FolderRollupDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rollups: List<FolderRollupEntity>)

    @Query("SELECT * FROM folder_rollups WHERE scanId = :scanId ORDER BY totalBytes DESC LIMIT :limit")
    suspend fun getLargestFolders(scanId: Long, limit: Int = 100): List<FolderRollupEntity>

    @Query("SELECT * FROM folder_rollups WHERE scanId = :scanId AND fileCount = 0")
    suspend fun getEmptyFolders(scanId: Long): List<FolderRollupEntity>

    @Query("SELECT * FROM folder_rollups WHERE scanId = :scanId AND oldestModified > 0 ORDER BY newestModified ASC LIMIT :limit")
    suspend fun getColdFolders(scanId: Long, limit: Int = 50): List<FolderRollupEntity>

    @Query("SELECT * FROM folder_rollups WHERE scanId = :scanId")
    suspend fun getAllForScan(scanId: Long): List<FolderRollupEntity>

    @Query("DELETE FROM folder_rollups WHERE scanId NOT IN (SELECT id FROM scan_snapshots)")
    suspend fun deleteOrphaned()
}

@Dao
interface FavouriteDao {
    @Query("SELECT * FROM favourites ORDER BY orderIndex ASC, addedAt DESC")
    fun observeAll(): Flow<List<FavouriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavouriteEntity)

    @Query("DELETE FROM favourites WHERE uri = :uri")
    suspend fun delete(uri: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE uri = :uri)")
    suspend fun isFavourite(uri: String): Boolean
}

@Dao
interface ExclusionDao {
    @Query("SELECT * FROM exclusions ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<ExclusionEntity>>

    @Query("SELECT uri FROM exclusions")
    suspend fun getAllUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExclusionEntity)

    @Query("DELETE FROM exclusions WHERE uri = :uri")
    suspend fun delete(uri: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 20")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface RecentAccessDao {
    @Query("SELECT * FROM recent_access ORDER BY accessedAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<RecentAccessEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentAccessEntity)

    @Query("DELETE FROM recent_access WHERE uri = :uri")
    suspend fun delete(uri: String)

    @Query("DELETE FROM recent_access")
    suspend fun clearAll()
}

@Dao
interface ScanLogDao {
    @Insert
    suspend fun insertAll(logs: List<ScanLogEntity>)

    @Query("SELECT * FROM scan_logs WHERE scanId = :scanId ORDER BY id DESC LIMIT 200")
    suspend fun getForScan(scanId: Long): List<ScanLogEntity>

    @Query("SELECT * FROM scan_logs ORDER BY id DESC LIMIT 200")
    fun observeLatest(): Flow<List<ScanLogEntity>>

    @Query("DELETE FROM scan_logs WHERE scanId NOT IN (SELECT id FROM scan_snapshots)")
    suspend fun deleteOrphaned()
}
