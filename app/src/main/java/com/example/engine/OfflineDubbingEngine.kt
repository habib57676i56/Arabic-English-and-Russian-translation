package com.example.engine

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.example.domain.OfflineModelCatalog
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class DubEngineStatus(
    val engineName: String,
    val isNeuralPiper: Boolean,
    val note: String? = null
)

class OfflineDubbingEngine(
    private val context: Context,
    private val modelDownloadManager: ModelDownloadManager
) {
    private val ttsMutex = Mutex()
    private val dubCacheDir = File(context.cacheDir, "dub_audio").apply { mkdirs() }

    private var offlineTts: OfflineTts? = null
    private var loadedPiperId: String? = null

    private var systemTts: TextToSpeech? = null
    private var systemTtsReady: Boolean = false

    private var activeMediaPlayer: MediaPlayer? = null

    init {
        initSystemTts()
    }

    private fun initSystemTts() {
        runCatching {
            systemTts = TextToSpeech(context.applicationContext) { status ->
                systemTtsReady = (status == TextToSpeech.SUCCESS)
            }
        }
    }

    fun inspectStatus(language: SupportedLanguage, gender: VoiceGender): DubEngineStatus {
        val spec = OfflineModelCatalog.findTtsSpec(language, gender)
        val piperReady = modelDownloadManager.resolvePiperFiles(spec) != null
        return if (piperReady) {
            val arabicGenderNote = if (language == SupportedLanguage.ARABIC && gender == VoiceGender.FEMALE) {
                "Open-source Piper Arabic currently provides Male (Kareem); using Kareem neural voice."
            } else null
            DubEngineStatus(
                engineName = spec.titleEn,
                isNeuralPiper = true,
                note = arabicGenderNote
            )
        } else {
            DubEngineStatus(
                engineName = "Android System TTS (Offline Fallback)",
                isNeuralPiper = false,
                note = "Download ${spec.titleEn} (~${spec.approxSizeMb} MB) in Models for natural neural dubbing."
            )
        }
    }

    suspend fun synthesizeToWav(
        text: String,
        language: SupportedLanguage,
        gender: VoiceGender,
        speed: Float,
        cueKey: String
    ): File? = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext null
        val spec = OfflineModelCatalog.findTtsSpec(language, gender)
        val piperFiles = modelDownloadManager.resolvePiperFiles(spec) ?: return@withContext null

        ttsMutex.withLock {
            runCatching {
                ensurePiperLoaded(spec.id, piperFiles)
                val tts = offlineTts ?: return@withContext null
                val outFile = File(dubCacheDir, "dub_${cueKey}_${spec.id}.wav")
                if (outFile.exists() && outFile.length() > 100L) {
                    return@withContext outFile
                }
                val generated = tts.generate(
                    text = text,
                    sid = 0,
                    speed = speed.coerceIn(0.75f, 1.5f)
                )
                if (generated.samples.isNotEmpty() && generated.save(outFile.absolutePath)) {
                    outFile
                } else {
                    null
                }
            }.getOrNull()
        }
    }

    fun speakCue(
        text: String,
        wavPath: String?,
        language: SupportedLanguage,
        gender: VoiceGender,
        speed: Float
    ) {
        stopSpeaking()
        if (!wavPath.isNullOrBlank()) {
            val wavFile = File(wavPath)
            if (wavFile.exists() && wavFile.length() > 100L) {
                runCatching {
                    val mp = MediaPlayer().apply {
                        setDataSource(wavFile.absolutePath)
                        prepare()
                        runCatching {
                            playbackParams = PlaybackParams().setSpeed(speed.coerceIn(0.75f, 1.5f))
                        }
                        setOnCompletionListener {
                            it.release()
                            if (activeMediaPlayer === it) activeMediaPlayer = null
                        }
                        start()
                    }
                    activeMediaPlayer = mp
                    return
                }
            }
        }

        // Fallback to Android System TTS (offline if device voice pack exists)
        val tts = systemTts
        if (tts != null && systemTtsReady && text.isNotBlank()) {
            val locale = when (language) {
                SupportedLanguage.ARABIC -> Locale("ar")
                SupportedLanguage.ENGLISH -> Locale.US
                SupportedLanguage.RUSSIAN -> Locale("ru", "RU")
            }
            tts.language = locale
            tts.setSpeechRate(speed.coerceIn(0.75f, 1.5f))
            selectMatchingSystemVoice(tts, locale, gender)?.let { tts.voice = it }
            val params = Bundle()
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "osama_dub_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching {
            activeMediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        activeMediaPlayer = null
        runCatching { systemTts?.stop() }
    }

    private fun ensurePiperLoaded(specId: String, files: PiperTtsModelFiles) {
        if (loadedPiperId == specId && offlineTts != null) return
        offlineTts?.release()
        offlineTts = null

        val vitsConfig = OfflineTtsVitsModelConfig(
            model = files.onnxPath,
            tokens = files.tokensPath,
            dataDir = files.espeakDataDir
        )
        val modelConfig = OfflineTtsModelConfig(
            vits = vitsConfig,
            numThreads = 2,
            debug = false,
            provider = "cpu"
        )
        val ttsConfig = OfflineTtsConfig(
            model = modelConfig,
            maxNumSentences = 2
        )
        offlineTts = OfflineTts(null, ttsConfig)
        loadedPiperId = specId
    }

    private fun selectMatchingSystemVoice(
        tts: TextToSpeech,
        locale: Locale,
        gender: VoiceGender
    ): Voice? {
        val voices = runCatching { tts.voices }.getOrNull() ?: return null
        val langMatches = voices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true) && !it.isNetworkConnectionRequired
        }
        if (langMatches.isEmpty()) return null
        val keyword = if (gender == VoiceGender.FEMALE) "female" else "male"
        return langMatches.firstOrNull {
            it.name.contains(keyword, ignoreCase = true) ||
                it.features?.any { f -> f.contains(keyword, ignoreCase = true) } == true
        } ?: langMatches.first()
    }

    fun clearDubCache() {
        dubCacheDir.listFiles()?.forEach { it.delete() }
    }

    fun release() {
        stopSpeaking()
        offlineTts?.release()
        offlineTts = null
        loadedPiperId = null
        runCatching { systemTts?.shutdown() }
        systemTts = null
    }
}
