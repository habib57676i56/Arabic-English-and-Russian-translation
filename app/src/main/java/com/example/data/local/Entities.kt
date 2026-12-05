package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "videos")
data class VideoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val title: String,
    val isRemoteUrl: Boolean = false,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val detectedSourceLang: String? = null,
    val targetLang: String = "ar",
    val subtitleCount: Int = 0,
    val status: String = "NEW", // NEW, PROCESSING, READY, ERROR
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subtitle_cues",
    foreignKeys = [
        ForeignKey(
            entity = VideoItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("videoId"), Index(value = ["videoId", "startMs"])]
)
data class SubtitleCueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: Long,
    val startMs: Long,
    val endMs: Long,
    val detectedLang: String,
    val sourceText: String,
    val translatedText: String,
    val targetLang: String,
    val dubWavPath: String? = null
)
