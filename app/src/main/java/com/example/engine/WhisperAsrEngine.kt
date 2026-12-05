package com.example.engine

import android.content.Context
import com.example.domain.OfflineModelSpec
import com.example.domain.SourceLanguageOption
import com.example.domain.SupportedLanguage
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentification
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationConfig
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationWhisperConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class RecognizedSpeechSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val detectedLanguageCode: String?
)

class WhisperAsrEngine(
    private val context: Context,
    private val modelDownloadManager: ModelDownloadManager
) {
    private val mutex = Mutex()
    private var vad: Vad? = null
    private var recognizer: OfflineRecognizer? = null
    private var spokenLangId: SpokenLanguageIdentification? = null
    private var loadedModelKey: String? = null

    suspend fun transcribeWindow(
        samples: FloatArray,
        windowOffsetMs: Long,
        modelSpec: OfflineModelSpec,
        sourceLanguageOption: SourceLanguageOption,
        numThreads: Int
    ): Result<List<RecognizedSpeechSegment>> = withContext(Dispatchers.Default) {
        mutex.withLock {
            try {
                if (samples.isEmpty()) return@withContext Result.success(emptyList())

                val files = modelDownloadManager.resolveWhisperFiles(modelSpec)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Whisper model '${modelSpec.titleEn}' is not downloaded yet.")
                    )

                ensureVadLoaded(numThreads)
                val targetKey = "${modelSpec.id}:${sourceLanguageOption.code}:$numThreads"
                ensureRecognizerLoaded(files, sourceLanguageOption, numThreads, targetKey)

                val currentVad = vad ?: return@withContext Result.failure(
                    IllegalStateException("Silero VAD failed to initialize")
                )
                val currentRecognizer = recognizer ?: return@withContext Result.failure(
                    IllegalStateException("Whisper recognizer failed to initialize")
                )

                currentVad.reset()
                val speechChunks = mutableListOf<Pair<Long, FloatArray>>()
                val windowSize = 512
                var pos = 0
                while (pos + windowSize <= samples.size) {
                    val frame = samples.copyOfRange(pos, pos + windowSize)
                    currentVad.acceptWaveform(frame)
                    while (!currentVad.empty()) {
                        val segment = currentVad.front()
                        currentVad.pop()
                        val startMs = windowOffsetMs + (segment.start * 1000L) / 16000L
                        speechChunks.add(startMs to segment.samples)
                    }
                    pos += windowSize
                }
                currentVad.flush()
                while (!currentVad.empty()) {
                    val segment = currentVad.front()
                    currentVad.pop()
                    val startMs = windowOffsetMs + (segment.start * 1000L) / 16000L
                    speechChunks.add(startMs to segment.samples)
                }

                // Fallback: if audio has loud ambient music and VAD yields no segments, check RMS energy
                if (speechChunks.isEmpty() && hasAudibleEnergy(samples)) {
                    val maxChunkSamples = 16000 * 10
                    var cursor = 0
                    while (cursor < samples.size) {
                        val end = (cursor + maxChunkSamples).coerceAtMost(samples.size)
                        if (end - cursor >= 16000) {
                            val slice = samples.copyOfRange(cursor, end)
                            val startMs = windowOffsetMs + (cursor * 1000L) / 16000L
                            speechChunks.add(startMs to slice)
                        }
                        cursor = end
                    }
                }

                val results = mutableListOf<RecognizedSpeechSegment>()
                for ((segStartMs, segSamples) in speechChunks) {
                    if (segSamples.size < 4000) continue // Ignore < 0.25s noise bursts
                    val segEndMs = segStartMs + (segSamples.size * 1000L) / 16000L

                    val detectedHint = if (sourceLanguageOption == SourceLanguageOption.AUTO) {
                        detectSpokenLangOrNull(segSamples)
                    } else {
                        sourceLanguageOption.code
                    }

                    val stream = currentRecognizer.createStream()
                    stream.acceptWaveform(segSamples, 16000)
                    currentRecognizer.decode(stream)
                    val result = currentRecognizer.getResult(stream)
                    stream.release()

                    val cleaned = cleanWhisperText(result.text)
                    if (cleaned.isNotBlank()) {
                        val langCode = result.lang.takeIf { it.isNotBlank() } ?: detectedHint
                        results.add(
                            RecognizedSpeechSegment(
                                startMs = segStartMs,
                                endMs = segEndMs.coerceAtLeast(segStartMs + 800L),
                                text = cleaned,
                                detectedLanguageCode = langCode
                            )
                        )
                    }
                }

                Result.success(results)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun detectSpokenLangOrNull(samples: FloatArray): String? {
        val slid = spokenLangId ?: return null
        return runCatching {
            val stream = slid.createStream()
            stream.acceptWaveform(samples, 16000)
            val lang = slid.compute(stream)
            stream.release()
            SupportedLanguage.fromCode(lang)?.code
        }.getOrNull()
    }

    private fun ensureVadLoaded(numThreads: Int) {
        if (vad != null) return
        val sileroConfig = SileroVadModelConfig(
            model = "silero_vad.int8.onnx",
            threshold = 0.42f,
            minSilenceDuration = 0.35f,
            minSpeechDuration = 0.25f,
            windowSize = 512,
            maxSpeechDuration = 12.0f
        )
        val vadConfig = VadModelConfig(
            sileroVadModelConfig = sileroConfig,
            sampleRate = 16000,
            numThreads = numThreads.coerceIn(1, 2),
            provider = "cpu",
            debug = false
        )
        vad = Vad(context.assets, vadConfig)
    }

    private fun ensureRecognizerLoaded(
        files: WhisperModelFiles,
        sourceLanguageOption: SourceLanguageOption,
        numThreads: Int,
        targetKey: String
    ) {
        if (loadedModelKey == targetKey && recognizer != null) return

        recognizer?.release()
        recognizer = null
        spokenLangId?.release()
        spokenLangId = null

        val whisperConfig = OfflineWhisperModelConfig(
            encoder = files.encoderPath,
            decoder = files.decoderPath,
            language = sourceLanguageOption.toSupportedLanguageOrNull()?.code ?: "",
            task = "transcribe",
            tailPaddings = -1
        )
        val modelConfig = OfflineModelConfig(
            whisper = whisperConfig,
            tokens = files.tokensPath,
            numThreads = numThreads.coerceIn(1, 6),
            debug = false,
            provider = "cpu",
            modelType = "whisper"
        )
        val recognizerConfig = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = modelConfig,
            decodingMethod = "greedy_search"
        )
        recognizer = OfflineRecognizer(null, recognizerConfig)

        if (sourceLanguageOption == SourceLanguageOption.AUTO) {
            runCatching {
                val slidConfig = SpokenLanguageIdentificationConfig(
                    whisper = SpokenLanguageIdentificationWhisperConfig(
                        encoder = files.encoderPath,
                        decoder = files.decoderPath,
                        tailPaddings = -1
                    ),
                    numThreads = numThreads.coerceIn(1, 4),
                    debug = false,
                    provider = "cpu"
                )
                spokenLangId = SpokenLanguageIdentification(null, slidConfig)
            }
        }

        loadedModelKey = targetKey
    }

    private fun hasAudibleEnergy(samples: FloatArray): Boolean {
        var sumSq = 0.0
        val step = (samples.size / 4000).coerceAtLeast(1)
        var count = 0
        var i = 0
        while (i < samples.size) {
            val s = samples[i].toDouble()
            sumSq += s * s
            count++
            i += step
        }
        val rms = if (count > 0) kotlin.math.sqrt(sumSq / count) else 0.0
        return rms > 0.008
    }

    private fun cleanWhisperText(raw: String): String {
        return raw
            .replace(Regex("<\\|[^|>]+\\|>"), "")
            .replace(Regex("\\[BLANK_AUDIO\\]|\\(music\\)|\\[Music\\]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun release() {
        recognizer?.release()
        recognizer = null
        spokenLangId?.release()
        spokenLangId = null
        vad?.release()
        vad = null
        loadedModelKey = null
    }
}
