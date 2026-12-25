package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cameraId: Int,
    val cameraName: String,
    val zone: String,
    val filePath: String,
    val thumbnailPath: String?,
    val startedAt: Long,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val resolution: String
)
