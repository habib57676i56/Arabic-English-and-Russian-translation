package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsDataStore
import com.example.data.local.SubtitleCueEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VideoItemEntity
import com.example.data.repository.VideoLibraryRepository
import com.example.di.AppContainer
import com.example.domain.OfflineModelCatalog
import com.example.domain.OfflineModelSpec
import com.example.domain.SourceLanguageOption
import com.example.domain.SubtitleStyleConfig
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import com.example.engine.AudioExtractorEngine
import com.example.engine.DubEngineStatus
import com.example.engine.ModelDownloadManager
import com.example.engine.ModelInstallState
import com.example.engine.OfflineDubbingEngine
import com.example.engine.OfflineTranslationEngine
import com.example.engine.PipelineProgressState
import com.example.engine.VideoTranslationCoordinator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: VideoLibraryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val modelDownloadManager: ModelDownloadManager,
    private val audioExtractorEngine: AudioExtractorEngine,
    private val translationEngine: OfflineTranslationEngine,
    private val dubbingEngine: OfflineDubbingEngine,
    private val coordinator: VideoTranslationCoordinator
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = settingsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val videos: StateFlow<List<VideoItemEntity>> = repository.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modelStates: StateFlow<Map<String, ModelInstallState>> = modelDownloadManager.modelStates

    val translationPacks: StateFlow<Map<SupportedLanguage, Boolean>> = translationEngine.downloadedPacks
    val downloadingPack: StateFlow<SupportedLanguage?> = translationEngine.downloadingPack

    val pipelineState: StateFlow<PipelineProgressState> = coordinator.state

    private val _diskUsageMb = MutableStateFlow(modelDownloadManager.totalDiskUsageMb())
    val diskUsageMb: StateFlow<Float> = _diskUsageMb.asStateFlow()

    init {
        viewModelScope.launch {
            translationEngine.refreshDownloadedPacks()
            _diskUsageMb.value = modelDownloadManager.totalDiskUsageMb()
        }
    }

    fun observeVideo(videoId: Long): Flow<VideoItemEntity?> = repository.observeVideo(videoId)

    fun observeCues(videoId: Long): Flow<List<SubtitleCueEntity>> = repository.observeCues(videoId)

    suspend fun openOrCreateVideo(
        uriString: String,
        title: String,
        isRemoteUrl: Boolean
    ): Long {
        val targetLang = preferences.value.targetLanguage.code
        return repository.addOrOpenVideo(uriString, title, isRemoteUrl, targetLang)
    }

    fun deleteVideo(videoId: Long) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
        }
    }

    fun savePlaybackProgress(videoId: Long, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            repository.updatePlaybackProgress(videoId, positionMs, durationMs)
        }
    }

    fun startTranslationPipeline(
        video: VideoItemEntity,
        currentPositionMs: Long,
        knownDurationMs: Long
    ) {
        val prefs = preferences.value
        coordinator.startRealTimePipeline(
            scope = viewModelScope,
            videoId = video.id,
            uriString = video.uriString,
            isRemoteUrl = video.isRemoteUrl,
            knownDurationMs = knownDurationMs.takeIf { it > 0L } ?: video.durationMs,
            startFromPositionMs = currentPositionMs,
            sourceOption = prefs.sourceLanguage,
            targetLanguage = prefs.targetLanguage,
            voiceGender = prefs.voiceGender,
            dubbingEnabled = prefs.dubbingEnabled,
            dubbingSpeed = prefs.dubbingSpeed,
            whisperModelId = prefs.preferredWhisperModelId,
            numThreads = prefs.inferenceThreads
        )
    }

    fun stopTranslationPipeline() {
        coordinator.cancelPipeline()
    }

    fun inspectDubbingStatus(language: SupportedLanguage, gender: VoiceGender): DubEngineStatus {
        return dubbingEngine.inspectStatus(language, gender)
    }

    fun speakCue(cue: SubtitleCueEntity, prefs: UserPreferences) {
        if (!prefs.dubbingEnabled) return
        val lang = SupportedLanguage.fromCode(cue.targetLang) ?: prefs.targetLanguage
        dubbingEngine.speakCue(
            text = cue.translatedText,
            wavPath = cue.dubWavPath,
            language = lang,
            gender = prefs.voiceGender,
            speed = prefs.dubbingSpeed
        )
    }

    fun stopDubbingAudio() {
        dubbingEngine.stopSpeaking()
    }

    fun buildSrtContent(cues: List<SubtitleCueEntity>, includeOriginal: Boolean): String {
        return repository.formatAsSrt(cues, includeOriginal)
    }

    fun downloadModel(spec: OfflineModelSpec) {
        viewModelScope.launch {
            modelDownloadManager.downloadAndInstall(spec)
            _diskUsageMb.value = modelDownloadManager.totalDiskUsageMb()
        }
    }

    fun cancelModelDownload(spec: OfflineModelSpec) {
        modelDownloadManager.cancelDownload(spec.id)
    }

    fun deleteModel(spec: OfflineModelSpec) {
        viewModelScope.launch {
            modelDownloadManager.deleteModel(spec)
            _diskUsageMb.value = modelDownloadManager.totalDiskUsageMb()
        }
    }

    fun downloadTranslationPack(language: SupportedLanguage) {
        viewModelScope.launch {
            translationEngine.downloadLanguagePack(language)
        }
    }

    fun deleteTranslationPack(language: SupportedLanguage) {
        viewModelScope.launch {
            translationEngine.deleteLanguagePack(language)
        }
    }

    fun clearAllCaches() {
        audioExtractorEngine.clearCache()
        dubbingEngine.clearDubCache()
    }

    fun setUiArabicRtl(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setUiArabicRtl(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setDarkTheme(enabled) }
    }

    fun setSourceLanguage(option: SourceLanguageOption) {
        viewModelScope.launch { settingsDataStore.setSourceLanguage(option) }
    }

    fun setTargetLanguage(language: SupportedLanguage) {
        viewModelScope.launch { settingsDataStore.setTargetLanguage(language) }
    }

    fun swapLanguages() {
        val prefs = preferences.value
        val currentSourceAsSupported = prefs.sourceLanguage.toSupportedLanguageOrNull() ?: return
        val currentTarget = prefs.targetLanguage
        viewModelScope.launch {
            settingsDataStore.setSourceLanguage(SourceLanguageOption.fromCode(currentTarget.code))
            settingsDataStore.setTargetLanguage(currentSourceAsSupported)
        }
    }

    fun setVoiceGender(gender: VoiceGender) {
        viewModelScope.launch { settingsDataStore.setVoiceGender(gender) }
    }

    fun setDubbingEnabled(enabled: Boolean) {
        if (!enabled) dubbingEngine.stopSpeaking()
        viewModelScope.launch { settingsDataStore.setDubbingEnabled(enabled) }
    }

    fun setOriginalAudioVolume(volume: Float) {
        viewModelScope.launch { settingsDataStore.setOriginalAudioVolume(volume) }
    }

    fun setDubbingSpeed(speed: Float) {
        viewModelScope.launch { settingsDataStore.setDubbingSpeed(speed) }
    }

    fun setPreferredWhisperModel(modelId: String) {
        viewModelScope.launch { settingsDataStore.setPreferredWhisperModel(modelId) }
    }

    fun setInferenceThreads(threads: Int) {
        viewModelScope.launch { settingsDataStore.setInferenceThreads(threads) }
    }

    fun updateSubtitleStyle(style: SubtitleStyleConfig) {
        viewModelScope.launch { settingsDataStore.updateSubtitleStyle(style) }
    }

    fun isAnyWhisperInstalled(): Boolean {
        val states = modelStates.value
        return states[OfflineModelCatalog.whisperTiny.id]?.isInstalled == true ||
            states[OfflineModelCatalog.whisperBase.id]?.isInstalled == true
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = container.repository,
                settingsDataStore = container.settingsDataStore,
                modelDownloadManager = container.modelDownloadManager,
                audioExtractorEngine = container.audioExtractorEngine,
                translationEngine = container.translationEngine,
                dubbingEngine = container.dubbingEngine,
                coordinator = container.coordinator
            ) as T
        }
    }
}
