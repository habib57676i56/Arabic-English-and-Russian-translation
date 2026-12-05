package com.example.data.repository

import com.example.data.local.SubtitleCueEntity
import com.example.data.local.SubtitleDao
import com.example.data.local.VideoDao
import com.example.data.local.VideoItemEntity
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class VideoLibraryRepository(
    private val videoDao: VideoDao,
    private val subtitleDao: SubtitleDao
) {
    val videosFlow: Flow<List<VideoItemEntity>> = videoDao.observeAllVideos()

    fun observeVideo(videoId: Long): Flow<VideoItemEntity?> = videoDao.observeVideoById(videoId)

    fun observeCues(videoId: Long): Flow<List<SubtitleCueEntity>> = subtitleDao.observeCuesForVideo(videoId)

    suspend fun getVideo(videoId: Long): VideoItemEntity? = videoDao.getVideoById(videoId)

    suspend fun getCues(videoId: Long): List<SubtitleCueEntity> = subtitleDao.getCuesForVideo(videoId)

    suspend fun addOrOpenVideo(
        uriString: String,
        title: String,
        isRemoteUrl: Boolean,
        targetLang: String
    ): Long {
        val existing = videoDao.getVideoByUri(uriString)
        if (existing != null) {
            val updated = existing.copy(updatedAt = System.currentTimeMillis())
            videoDao.updateVideo(updated)
            return existing.id
        }
        return videoDao.insertVideo(
            VideoItemEntity(
                uriString = uriString,
                title = title,
                isRemoteUrl = isRemoteUrl,
                targetLang = targetLang
            )
        )
    }

    suspend fun updatePlaybackProgress(videoId: Long, positionMs: Long, durationMs: Long) {
        videoDao.updatePlaybackProgress(videoId, positionMs, durationMs)
    }

    suspend fun clearCues(videoId: Long) {
        subtitleDao.deleteCuesForVideo(videoId)
    }

    suspend fun insertCue(cue: SubtitleCueEntity): Long {
        return subtitleDao.insertCue(cue)
    }

    suspend fun updateDubPath(cueId: Long, wavPath: String?) {
        subtitleDao.updateDubPath(cueId, wavPath)
    }

    suspend fun updateTranslationSummary(
        videoId: Long,
        status: String,
        detectedLang: String?,
        targetLang: String,
        subtitleCount: Int
    ) {
        videoDao.updateTranslationSummary(
            videoId = videoId,
            status = status,
            detectedLang = detectedLang,
            targetLang = targetLang,
            subtitleCount = subtitleCount
        )
    }

    suspend fun deleteVideo(videoId: Long) {
        videoDao.deleteVideoById(videoId)
    }

    fun formatAsSrt(cues: List<SubtitleCueEntity>, includeOriginal: Boolean = false): String {
        val sb = StringBuilder()
        cues.forEachIndexed { index, cue ->
            sb.append(index + 1).append('\n')
            sb.append(formatSrtTime(cue.startMs))
                .append(" --> ")
                .append(formatSrtTime(cue.endMs))
                .append('\n')
            sb.append(cue.translatedText.trim()).append('\n')
            if (includeOriginal && cue.sourceText.isNotBlank() && cue.sourceText != cue.translatedText) {
                sb.append(cue.sourceText.trim()).append('\n')
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun formatSrtTime(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val hours = safeMs / 3_600_000L
        val minutes = (safeMs % 3_600_000L) / 60_000L
        val seconds = (safeMs % 60_000L) / 1_000L
        val millis = safeMs % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
