package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY updatedAt DESC")
    fun observeAllVideos(): Flow<List<VideoItemEntity>>

    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    fun observeVideoById(videoId: Long): Flow<VideoItemEntity?>

    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoById(videoId: Long): VideoItemEntity?

    @Query("SELECT * FROM videos WHERE uriString = :uriString LIMIT 1")
    suspend fun getVideoByUri(uriString: String): VideoItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoItemEntity): Long

    @Update
    suspend fun updateVideo(video: VideoItemEntity)

    @Query("UPDATE videos SET lastPositionMs = :positionMs, durationMs = :durationMs, updatedAt = :updatedAt WHERE id = :videoId")
    suspend fun updatePlaybackProgress(videoId: Long, positionMs: Long, durationMs: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE videos SET status = :status, detectedSourceLang = :detectedLang, targetLang = :targetLang, subtitleCount = :subtitleCount, updatedAt = :updatedAt WHERE id = :videoId")
    suspend fun updateTranslationSummary(
        videoId: Long,
        status: String,
        detectedLang: String?,
        targetLang: String,
        subtitleCount: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM videos WHERE id = :videoId")
    suspend fun deleteVideoById(videoId: Long)
}

@Dao
interface SubtitleDao {
    @Query("SELECT * FROM subtitle_cues WHERE videoId = :videoId ORDER BY startMs ASC")
    fun observeCuesForVideo(videoId: Long): Flow<List<SubtitleCueEntity>>

    @Query("SELECT * FROM subtitle_cues WHERE videoId = :videoId ORDER BY startMs ASC")
    suspend fun getCuesForVideo(videoId: Long): List<SubtitleCueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCues(cues: List<SubtitleCueEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCue(cue: SubtitleCueEntity): Long

    @Query("UPDATE subtitle_cues SET dubWavPath = :wavPath WHERE id = :cueId")
    suspend fun updateDubPath(cueId: Long, wavPath: String?)

    @Query("DELETE FROM subtitle_cues WHERE videoId = :videoId")
    suspend fun deleteCuesForVideo(videoId: Long)
}

@Database(
    entities = [VideoItemEntity::class, SubtitleCueEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun subtitleDao(): SubtitleDao
}
