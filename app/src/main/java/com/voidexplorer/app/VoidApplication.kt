package com.voidexplorer.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.voidexplorer.app.data.local.db.VoidDatabase
import com.voidexplorer.app.data.local.prefs.VoidPreferencesStore
import com.voidexplorer.app.data.ops.VoidFileOperations
import com.voidexplorer.app.data.scanner.VoidScannerEngine
import com.voidexplorer.app.data.storage.StorageRepository

/**
 * Lightweight manual dependency container (zero reflection overhead for fast mid-range startups).
 */
class VoidContainer(appContext: Application) {
    val database: VoidDatabase by lazy { VoidDatabase.create(appContext) }
    val preferences: VoidPreferencesStore by lazy { VoidPreferencesStore(appContext) }
    val storageRepository: StorageRepository by lazy { StorageRepository(appContext, database) }
    val fileOperations: VoidFileOperations by lazy { VoidFileOperations(appContext, database, storageRepository) }
    val scannerEngine: VoidScannerEngine by lazy { VoidScannerEngine(appContext, database, storageRepository) }
}

class VoidApplication : Application(), ImageLoaderFactory {
    lateinit var container: VoidContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = VoidContainer(this)
    }

    /**
     * Memory-conscious Coil ImageLoader capped at 15% of app heap with bounded disk cache.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(false)
            .allowHardware(true)
            .build()
    }
}
