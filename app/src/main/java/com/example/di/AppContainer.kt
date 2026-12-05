package com.example.di

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.VideoLibraryRepository
import com.example.engine.AudioExtractorEngine
import com.example.engine.ModelDownloadManager
import com.example.engine.OfflineDubbingEngine
import com.example.engine.OfflineTranslationEngine
import com.example.engine.VideoTranslationCoordinator
import com.example.engine.WhisperAsrEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "osama_translate_db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }

    val settingsDataStore: SettingsDataStore by lazy {
        SettingsDataStore(appContext)
    }

    val repository: VideoLibraryRepository by lazy {
        VideoLibraryRepository(database.videoDao(), database.subtitleDao())
    }

    val modelDownloadManager: ModelDownloadManager by lazy {
        ModelDownloadManager(appContext)
    }

    val audioExtractorEngine: AudioExtractorEngine by lazy {
        AudioExtractorEngine(appContext)
    }

    val whisperAsrEngine: WhisperAsrEngine by lazy {
        WhisperAsrEngine(appContext, modelDownloadManager)
    }

    val translationEngine: OfflineTranslationEngine by lazy {
        OfflineTranslationEngine()
    }

    val dubbingEngine: OfflineDubbingEngine by lazy {
        OfflineDubbingEngine(appContext, modelDownloadManager)
    }

    private val coordinatorLazy = lazy {
        VideoTranslationCoordinator(
            repository = repository,
            modelDownloadManager = modelDownloadManager,
            audioExtractorEngine = audioExtractorEngine,
            whisperAsrEngine = whisperAsrEngine,
            translationEngine = translationEngine,
            dubbingEngine = dubbingEngine
        )
    }
    val coordinator: VideoTranslationCoordinator by coordinatorLazy

    private var released = false

    fun release() {
        if (released) return
        released = true
        if (coordinatorLazy.isInitialized()) {
            runCatching { coordinatorLazy.value.cancelPipeline() }
        }
    }
}

class OsamaTranslateApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        container.release()
    }
}
