package com.example.engine

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

class AudioExtractorEngine(private val context: Context) {

    private val tempAudioDir = File(context.cacheDir, "extracted_pcm").apply { mkdirs() }

    suspend fun probeVideoDurationMs(uriString: String, isRemoteUrl: Boolean): Long =
        withContext(Dispatchers.IO) {
            if (!isRemoteUrl) {
                runCatching {
                    val retriever = MediaMetadataRetriever()
                    retriever.setDataSource(context, Uri.parse(uriString))
                    val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    retriever.release()
                    durationStr?.toLongOrNull() ?: 0L
                }.getOrDefault(0L)
            } else {
                0L
            }
        }

    suspend fun extractPcmWindow(
        uriString: String,
        isRemoteUrl: Boolean,
        startMs: Long,
        durationMs: Long,
        windowTag: String
    ): Result<FloatArray> = withContext(Dispatchers.IO) {
        val outWav = File(tempAudioDir, "win_${windowTag}.wav")
        try {
            val ffmpegInput = if (!isRemoteUrl && uriString.startsWith("content://")) {
                FFmpegKitConfig.getSafParameterForRead(context, Uri.parse(uriString))
            } else {
                uriString
            }

            val startSec = String.format(Locale.US, "%.3f", startMs / 1000.0)
            val durSec = String.format(Locale.US, "%.3f", durationMs / 1000.0)

            val command = buildString {
                append("-y ")
                if (startMs > 0L) {
                    append("-ss ").append(startSec).append(' ')
                }
                append("-t ").append(durSec).append(' ')
                append("-i \"").append(ffmpegInput).append("\" ")
                append("-vn -acodec pcm_s16le -ar 16000 -ac 1 ")
                append("\"").append(outWav.absolutePath).append("\"")
            }

            val session = FFmpegKit.execute(command)
            if (!ReturnCode.isSuccess(session.returnCode) || !outWav.exists() || outWav.length() <= 44L) {
                val logs = session.allLogsAsString?.takeLast(300).orEmpty()
                return@withContext Result.failure(
                    IllegalStateException("FFmpeg audio extraction failed (code ${session.returnCode}): $logs")
                )
            }

            val samples = readWavPcm16ToFloat(outWav)
            Result.success(samples)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            outWav.delete()
        }
    }

    /**
     * Parses RIFF/WAV chunks reliably (handles optional LIST/INFO metadata chunks before "data")
     * and normalizes 16-bit signed PCM into [-1f, 1f] for Silero VAD & Whisper.
     */
    fun readWavPcm16ToFloat(wavFile: File): FloatArray {
        val bytes = FileInputStream(wavFile).use { it.readBytes() }
        if (bytes.size < 44) return FloatArray(0)

        var offset = 12 // Skip RIFF + size + WAVE
        var dataStart = 44
        var dataSize = bytes.size - 44

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            if (chunkId == "data") {
                dataStart = offset + 8
                dataSize = chunkSize.coerceAtMost(bytes.size - dataStart).coerceAtLeast(0)
                break
            }
            val paddedSize = if (chunkSize % 2 == 1) chunkSize + 1 else chunkSize
            offset += 8 + paddedSize.coerceAtLeast(0)
        }

        val sampleCount = dataSize / 2
        if (sampleCount <= 0) return FloatArray(0)

        val result = FloatArray(sampleCount)
        val bb = ByteBuffer.wrap(bytes, dataStart, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            result[i] = bb.short / 32768.0f
        }
        return result
    }

    fun clearCache() {
        tempAudioDir.listFiles()?.forEach { it.delete() }
    }
}
