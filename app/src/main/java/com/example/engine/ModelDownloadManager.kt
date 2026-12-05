package com.example.engine

import android.content.Context
import com.example.domain.ModelCategory
import com.example.domain.OfflineModelCatalog
import com.example.domain.OfflineModelSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ModelInstallState(
    val spec: OfflineModelSpec,
    val isInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val isExtracting: Boolean = false,
    val progress: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 0f,
    val installedSizeMb: Float = 0f,
    val error: String? = null
)

data class WhisperModelFiles(
    val encoderPath: String,
    val decoderPath: String,
    val tokensPath: String
)

data class PiperTtsModelFiles(
    val onnxPath: String,
    val tokensPath: String,
    val espeakDataDir: String
)

class ModelDownloadManager(private val context: Context) {

    private val modelsRoot = File(context.filesDir, "offline_models").apply { mkdirs() }
    private val downloadsTempDir = File(context.cacheDir, "model_downloads").apply { mkdirs() }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val activeJobs = mutableMapOf<String, Job>()

    private val _modelStates = MutableStateFlow<Map<String, ModelInstallState>>(emptyMap())
    val modelStates: StateFlow<Map<String, ModelInstallState>> = _modelStates.asStateFlow()

    init {
        refreshAllStates()
    }

    fun refreshAllStates() {
        val updated = OfflineModelCatalog.allModels.associate { spec ->
            val dir = modelDir(spec)
            val installed = isModelValid(spec, dir)
            val sizeMb = if (installed) folderSizeBytes(dir) / (1024f * 1024f) else 0f
            val prev = _modelStates.value[spec.id]
            spec.id to ModelInstallState(
                spec = spec,
                isInstalled = installed,
                isDownloading = prev?.isDownloading == true,
                isExtracting = prev?.isExtracting == true,
                progress = if (installed) 1f else (prev?.progress ?: 0f),
                downloadedMb = prev?.downloadedMb ?: 0f,
                totalMb = prev?.totalMb ?: spec.approxSizeMb.toFloat(),
                installedSizeMb = sizeMb,
                error = prev?.error
            )
        }
        _modelStates.value = updated
    }

    fun modelDir(spec: OfflineModelSpec): File = File(modelsRoot, spec.folderName)

    fun resolveWhisperFiles(spec: OfflineModelSpec): WhisperModelFiles? {
        val dir = modelDir(spec)
        if (!dir.exists()) return null
        val allFiles = dir.walkTopDown().filter { it.isFile }.toList()
        val encoder = allFiles.firstOrNull { it.name.endsWith("-encoder.int8.onnx") }
            ?: allFiles.firstOrNull { it.name.endsWith("-encoder.onnx") }
            ?: return null
        val decoder = allFiles.firstOrNull { it.name.endsWith("-decoder.int8.onnx") }
            ?: allFiles.firstOrNull { it.name.endsWith("-decoder.onnx") }
            ?: return null
        val tokens = allFiles.firstOrNull { it.name.endsWith("-tokens.txt") || it.name == "tokens.txt" }
            ?: return null
        return WhisperModelFiles(encoder.absolutePath, decoder.absolutePath, tokens.absolutePath)
    }

    fun resolvePiperFiles(spec: OfflineModelSpec): PiperTtsModelFiles? {
        val dir = modelDir(spec)
        if (!dir.exists()) return null
        val allFiles = dir.walkTopDown().toList()
        val onnx = allFiles.firstOrNull { it.isFile && it.name.endsWith(".onnx") } ?: return null
        val tokens = allFiles.firstOrNull { it.isFile && it.name == "tokens.txt" } ?: return null
        val espeakDir = allFiles.firstOrNull { it.isDirectory && it.name == "espeak-ng-data" } ?: return null
        return PiperTtsModelFiles(onnx.absolutePath, tokens.absolutePath, espeakDir.absolutePath)
    }

    fun isModelValid(spec: OfflineModelSpec, dir: File = modelDir(spec)): Boolean {
        return when (spec.category) {
            ModelCategory.ASR_WHISPER -> resolveWhisperFiles(spec) != null
            ModelCategory.TTS_PIPER -> resolvePiperFiles(spec) != null
        }
    }

    fun totalDiskUsageMb(): Float {
        return folderSizeBytes(modelsRoot) / (1024f * 1024f)
    }

    suspend fun downloadAndInstall(spec: OfflineModelSpec): Result<Unit> = withContext(Dispatchers.IO) {
        val currentJob = currentCoroutineContext()[Job]
        if (currentJob != null) {
            activeJobs[spec.id] = currentJob
        }

        val tempArchive = File(downloadsTempDir, "${spec.id}.tar.bz2.part")
        val targetDir = modelDir(spec)
        val stagingDir = File(modelsRoot, "${spec.folderName}_staging")

        try {
            updateState(spec.id) {
                it.copy(
                    isDownloading = true,
                    isExtracting = false,
                    progress = 0f,
                    downloadedMb = 0f,
                    totalMb = spec.approxSizeMb.toFloat(),
                    error = null
                )
            }

            val request = Request.Builder().url(spec.downloadUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body ?: throw IllegalStateException("Empty download response")
                val totalBytes = body.contentLength().takeIf { it > 0 }
                    ?: (spec.approxSizeMb * 1024L * 1024L)

                body.byteStream().use { input ->
                    FileOutputStream(tempArchive).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        var lastUiUpdate = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate > 120L) {
                                lastUiUpdate = now
                                val ratio = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.90f)
                                updateState(spec.id) {
                                    it.copy(
                                        progress = ratio,
                                        downloadedMb = downloaded / (1024f * 1024f),
                                        totalMb = totalBytes / (1024f * 1024f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            updateState(spec.id) {
                it.copy(isDownloading = false, isExtracting = true, progress = 0.92f)
            }

            stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            extractTarBz2(tempArchive, stagingDir, spec)

            targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                stagingDir.copyRecursively(targetDir, overwrite = true)
                stagingDir.deleteRecursively()
            }

            if (!isModelValid(spec, targetDir)) {
                targetDir.deleteRecursively()
                throw IllegalStateException("Extracted model files were incomplete")
            }

            val finalSizeMb = folderSizeBytes(targetDir) / (1024f * 1024f)
            updateState(spec.id) {
                it.copy(
                    isInstalled = true,
                    isDownloading = false,
                    isExtracting = false,
                    progress = 1f,
                    installedSizeMb = finalSizeMb,
                    error = null
                )
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            stagingDir.deleteRecursively()
            updateState(spec.id) {
                it.copy(isDownloading = false, isExtracting = false, progress = 0f, error = null)
            }
            throw ce
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            updateState(spec.id) {
                it.copy(
                    isDownloading = false,
                    isExtracting = false,
                    progress = 0f,
                    error = e.localizedMessage ?: "Download failed"
                )
            }
            Result.failure(e)
        } finally {
            tempArchive.delete()
            activeJobs.remove(spec.id)
        }
    }

    fun cancelDownload(modelId: String) {
        activeJobs[modelId]?.cancel()
        activeJobs.remove(modelId)
    }

    suspend fun deleteModel(spec: OfflineModelSpec) = withContext(Dispatchers.IO) {
        cancelDownload(spec.id)
        modelDir(spec).deleteRecursively()
        updateState(spec.id) {
            it.copy(
                isInstalled = false,
                isDownloading = false,
                isExtracting = false,
                progress = 0f,
                installedSizeMb = 0f,
                error = null
            )
        }
    }

    private suspend fun extractTarBz2(archive: File, destDir: File, spec: OfflineModelSpec) {
        val canonicalDest = destDir.canonicalFile
        FileInputStream(archive).use { fis ->
            BufferedInputStream(fis, 64 * 1024).use { bis ->
                BZip2CompressorInputStream(bis).use { bzIn ->
                    TarArchiveInputStream(bzIn).use { tarIn ->
                        var entry = tarIn.nextEntry
                        val buffer = ByteArray(64 * 1024)
                        while (entry != null) {
                            currentCoroutineContext().ensureActive()
                            val name = entry.name

                            // Optimize phone storage: skip redundant fp32 weights & test wavs in Whisper archives
                            val shouldSkip = spec.category == ModelCategory.ASR_WHISPER && (
                                name.contains("/test_wavs/") ||
                                    name.endsWith("-encoder.onnx") ||
                                    name.endsWith("-decoder.onnx")
                                )

                            if (!shouldSkip) {
                                val outFile = File(destDir, name)
                                // Guard against Zip-Slip path traversal
                                if (!outFile.canonicalPath.startsWith(canonicalDest.path)) {
                                    throw SecurityException("Blocked unsafe archive entry: $name")
                                }
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos ->
                                        while (true) {
                                            val count = tarIn.read(buffer)
                                            if (count == -1) break
                                            fos.write(buffer, 0, count)
                                        }
                                    }
                                }
                            }
                            entry = tarIn.nextEntry
                        }
                    }
                }
            }
        }
    }

    private fun updateState(modelId: String, transform: (ModelInstallState) -> ModelInstallState) {
        _modelStates.update { map ->
            val current = map[modelId] ?: return@update map
            map + (modelId to transform(current))
        }
    }

    private fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
