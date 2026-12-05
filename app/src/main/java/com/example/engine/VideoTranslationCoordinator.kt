package com.example.engine

import com.example.data.local.SubtitleCueEntity
import com.example.data.repository.VideoLibraryRepository
import com.example.domain.OfflineModelCatalog
import com.example.domain.SourceLanguageOption
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PipelineStage {
    IDLE,
    PREPARING_MODELS,
    EXTRACTING_AUDIO,
    RECOGNIZING_SPEECH,
    TRANSLATING,
    SYNTHESIZING_DUB,
    LIVE_READY,
    ERROR
}

data class PipelineProgressState(
    val isRunning: Boolean = false,
    val stage: PipelineStage = PipelineStage.IDLE,
    val progress: Float = 0f,
    val statusDetail: String = "",
    val detectedLanguage: SupportedLanguage? = null,
    val processedWindows: Int = 0,
    val totalWindows: Int = 0,
    val errorMessage: String? = null
)

class VideoTranslationCoordinator(
    private val repository: VideoLibraryRepository,
    private val modelDownloadManager: ModelDownloadManager,
    private val audioExtractorEngine: AudioExtractorEngine,
    private val whisperAsrEngine: WhisperAsrEngine,
    private val translationEngine: OfflineTranslationEngine,
    private val dubbingEngine: OfflineDubbingEngine
) {
    private val _state = MutableStateFlow(PipelineProgressState())
    val state: StateFlow<PipelineProgressState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun startRealTimePipeline(
        scope: CoroutineScope,
        videoId: Long,
        uriString: String,
        isRemoteUrl: Boolean,
        knownDurationMs: Long,
        startFromPositionMs: Long,
        sourceOption: SourceLanguageOption,
        targetLanguage: SupportedLanguage,
        voiceGender: VoiceGender,
        dubbingEnabled: Boolean,
        dubbingSpeed: Float,
        whisperModelId: String,
        numThreads: Int
    ) {
        activeJob?.cancel()
        activeJob = scope.launch(Dispatchers.IO) {
            try {
                val whisperSpec = OfflineModelCatalog.allModels.firstOrNull { it.id == whisperModelId }
                    ?: OfflineModelCatalog.whisperTiny

                // 1. Verify Whisper model is installed; auto-download if needed
                if (!modelDownloadManager.isModelValid(whisperSpec)) {
                    _state.value = PipelineProgressState(
                        isRunning = true,
                        stage = PipelineStage.PREPARING_MODELS,
                        progress = 0.05f,
                        statusDetail = "Downloading ${whisperSpec.titleEn} (~${whisperSpec.approxSizeMb} MB)..."
                    )
                    val dlResult = modelDownloadManager.downloadAndInstall(whisperSpec)
                    if (dlResult.isFailure) {
                        throw dlResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to download Whisper model")
                    }
                }

                // 2. Ensure target ML Kit translation pack is ready
                _state.value = PipelineProgressState(
                    isRunning = true,
                    stage = PipelineStage.PREPARING_MODELS,
                    progress = 0.12f,
                    statusDetail = "Preparing offline translation pack (${targetLanguage.englishName})..."
                )
                translationEngine.downloadLanguagePack(targetLanguage)

                // 3. Determine video duration
                val probedDuration = if (knownDurationMs > 0L) {
                    knownDurationMs
                } else {
                    audioExtractorEngine.probeVideoDurationMs(uriString, isRemoteUrl)
                }
                val effectiveDurationMs = if (probedDuration > 0L) probedDuration else 120_000L

                val windowLengthMs = 25_000L
                val totalWindows = ((effectiveDurationMs + windowLengthMs - 1) / windowLengthMs).toInt().coerceAtLeast(1)

                // Process starting from the current playback window first so subtitles appear live immediately
                val currentWinIdx = (startFromPositionMs / windowLengthMs).toInt().coerceIn(0, totalWindows - 1)
                val orderedWindows = (currentWinIdx until totalWindows).toList() + (0 until currentWinIdx).toList()

                repository.clearCues(videoId)
                repository.updateTranslationSummary(
                    videoId = videoId,
                    status = "PROCESSING",
                    detectedLang = null,
                    targetLang = targetLanguage.code,
                    subtitleCount = 0
                )

                var totalCuesCount = 0
                var dominantDetectedLang: SupportedLanguage? = null

                for ((stepIdx, winIdx) in orderedWindows.withIndex()) {
                    ensureActive()
                    val winStartMs = winIdx * windowLengthMs
                    val winDurMs = (effectiveDurationMs - winStartMs).coerceAtMost(windowLengthMs)
                    if (winDurMs < 500L) continue

                    _state.update {
                        it.copy(
                            isRunning = true,
                            stage = PipelineStage.EXTRACTING_AUDIO,
                            progress = (stepIdx.toFloat() / totalWindows).coerceIn(0.05f, 0.95f),
                            processedWindows = stepIdx,
                            totalWindows = totalWindows,
                            statusDetail = "FFmpeg extracting audio window ${stepIdx + 1}/$totalWindows..."
                        )
                    }

                    val pcmResult = audioExtractorEngine.extractPcmWindow(
                        uriString = uriString,
                        isRemoteUrl = isRemoteUrl,
                        startMs = winStartMs,
                        durationMs = winDurMs,
                        windowTag = "${videoId}_$winIdx"
                    )

                    if (pcmResult.isFailure) {
                        if (stepIdx == 0 && totalWindows == 1) {
                            throw pcmResult.exceptionOrNull()
                                ?: IllegalStateException("Audio extraction failed")
                        }
                        continue
                    }

                    val samples = pcmResult.getOrNull() ?: FloatArray(0)
                    if (samples.isEmpty()) continue

                    _state.update {
                        it.copy(
                            stage = PipelineStage.RECOGNIZING_SPEECH,
                            statusDetail = "Whisper & Silero VAD recognizing speech (${stepIdx + 1}/$totalWindows)..."
                        )
                    }

                    val asrResult = whisperAsrEngine.transcribeWindow(
                        samples = samples,
                        windowOffsetMs = winStartMs,
                        modelSpec = whisperSpec,
                        sourceLanguageOption = sourceOption,
                        numThreads = numThreads
                    )
                    if (asrResult.isFailure) {
                        throw asrResult.exceptionOrNull()
                            ?: IllegalStateException("Whisper recognition failed")
                    }

                    val segments = asrResult.getOrNull().orEmpty()
                    for (segment in segments) {
                        ensureActive()
                        _state.update {
                            it.copy(
                                stage = PipelineStage.TRANSLATING,
                                statusDetail = "Translating offline to ${targetLanguage.englishName}..."
                            )
                        }

                        val detectedLang = sourceOption.toSupportedLanguageOrNull()
                            ?: translationEngine.detectLanguageAmongSupported(
                                text = segment.text,
                                whisperHintCode = segment.detectedLanguageCode
                            )
                        if (dominantDetectedLang == null) {
                            dominantDetectedLang = detectedLang
                        }

                        val translatedText = translationEngine
                            .translate(segment.text, detectedLang, targetLanguage)
                            .getOrElse { segment.text }

                        var dubWavPath: String? = null
                        if (dubbingEnabled && translatedText.isNotBlank()) {
                            _state.update {
                                it.copy(
                                    stage = PipelineStage.SYNTHESIZING_DUB,
                                    statusDetail = "Generating natural dubbing voice..."
                                )
                            }
                            dubWavPath = dubbingEngine.synthesizeToWav(
                                text = translatedText,
                                language = targetLanguage,
                                gender = voiceGender,
                                speed = dubbingSpeed,
                                cueKey = "${videoId}_${segment.startMs}"
                            )?.absolutePath
                        }

                        repository.insertCue(
                            SubtitleCueEntity(
                                videoId = videoId,
                                startMs = segment.startMs,
                                endMs = segment.endMs,
                                detectedLang = detectedLang.code,
                                sourceText = segment.text,
                                translatedText = translatedText,
                                targetLang = targetLanguage.code,
                                dubWavPath = dubWavPath
                            )
                        )
                        totalCuesCount++

                        repository.updateTranslationSummary(
                            videoId = videoId,
                            status = "PROCESSING",
                            detectedLang = dominantDetectedLang.code,
                            targetLang = targetLanguage.code,
                            subtitleCount = totalCuesCount
                        )
                    }

                    _state.update {
                        it.copy(
                            detectedLanguage = dominantDetectedLang,
                            processedWindows = stepIdx + 1,
                            totalWindows = totalWindows,
                            progress = ((stepIdx + 1).toFloat() / totalWindows).coerceIn(0f, 1f)
                        )
                    }
                }

                repository.updateTranslationSummary(
                    videoId = videoId,
                    status = "READY",
                    detectedLang = dominantDetectedLang?.code,
                    targetLang = targetLanguage.code,
                    subtitleCount = totalCuesCount
                )

                _state.value = PipelineProgressState(
                    isRunning = false,
                    stage = PipelineStage.LIVE_READY,
                    progress = 1f,
                    detectedLanguage = dominantDetectedLang,
                    processedWindows = totalWindows,
                    totalWindows = totalWindows,
                    statusDetail = "Ready • $totalCuesCount translated cues"
                )
            } catch (_: CancellationException) {
                _state.update { it.copy(isRunning = false, stage = PipelineStage.IDLE, statusDetail = "Stopped") }
            } catch (e: Exception) {
                repository.updateTranslationSummary(
                    videoId = videoId,
                    status = "ERROR",
                    detectedLang = null,
                    targetLang = targetLanguage.code,
                    subtitleCount = 0
                )
                _state.value = PipelineProgressState(
                    isRunning = false,
                    stage = PipelineStage.ERROR,
                    progress = 0f,
                    errorMessage = e.localizedMessage ?: "Translation pipeline error",
                    statusDetail = e.localizedMessage ?: "Error"
                )
            }
        }
    }

    fun cancelPipeline() {
        activeJob?.cancel()
        activeJob = null
        _state.update { it.copy(isRunning = false, stage = PipelineStage.IDLE) }
    }
}
