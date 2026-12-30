package com.raulalvarado.nakama

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.raulalvarado.nakama.data.CatalogRepository
import com.raulalvarado.nakama.data.CoverPreloader
import com.raulalvarado.nakama.data.GoogleCastManager
import com.raulalvarado.nakama.data.LocalCastServer
import com.raulalvarado.nakama.data.NakamaDatabase
import com.raulalvarado.nakama.data.isTelevisionDevice
import com.raulalvarado.nakama.data.ProfileStore
import com.raulalvarado.nakama.data.ProgressRepository
import com.raulalvarado.nakama.data.ServerStatusRepository
import com.raulalvarado.nakama.data.UpdateRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val api = com.raulalvarado.nakama.data.ApiClient.api
    val catalogRepository = CatalogRepository(appContext, api)
    val progressRepository = ProgressRepository(NakamaDatabase.get(appContext).progressDao(), api)
    val profileStore = ProfileStore(appContext)
    val coverPreloader = CoverPreloader(appContext)
    val serverStatusRepository = ServerStatusRepository()
    val updateRepository = UpdateRepository(appContext)
    val googleCastManager: GoogleCastManager by lazy { GoogleCastManager(appContext) }
}

class NakamaApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (isTelevisionDevice()) {
            LocalCastServer.start(this)
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("cover_cache"))
                .maxSizeBytes(128L * 1024 * 1024)
                .build()
        }
        .build()
}
