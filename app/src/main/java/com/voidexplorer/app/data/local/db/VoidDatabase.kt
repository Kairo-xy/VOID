package com.voidexplorer.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScanSnapshotEntity::class,
        FileIndexEntity::class,
        FolderRollupEntity::class,
        FavouriteEntity::class,
        ExclusionEntity::class,
        SearchHistoryEntity::class,
        RecentAccessEntity::class,
        ScanLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class VoidDatabase : RoomDatabase() {
    abstract fun scanSnapshotDao(): ScanSnapshotDao
    abstract fun fileIndexDao(): FileIndexDao
    abstract fun folderRollupDao(): FolderRollupDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun exclusionDao(): ExclusionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun recentAccessDao(): RecentAccessDao
    abstract fun scanLogDao(): ScanLogDao

    companion object {
        private const val DB_NAME = "void_storage.db"

        fun create(context: Context): VoidDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                VoidDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
        }
    }
}
