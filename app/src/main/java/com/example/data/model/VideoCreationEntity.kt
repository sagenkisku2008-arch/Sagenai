package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_creations")
data class VideoCreationEntity(
    @PrimaryKey val jobId: String,
    val prompt: String,
    val mode: String,
    val style: String,
    val durationSeconds: Int,
    val resolution: String,
    val status: String,
    val progress: Int = 0,
    val currentStep: String = "",
    val clipsCompleted: Int = 0,
    val totalClips: Int = 1,
    val remoteVideoUrl: String? = null,
    val localFilePath: String? = null,
    val savedToGalleryUri: String? = null,
    val sourceImageUri: String? = null,
    val modelName: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val jobStatusEnum: JobStatus
        get() = JobStatus.fromApiValue(status)

    val modeEnum: GenerationMode
        get() = GenerationMode.fromApiValue(mode)

    val styleEnum: VideoStyle
        get() = VideoStyle.fromApiValue(style)

    val resolutionEnum: VideoResolution
        get() = VideoResolution.fromApiValue(resolution)
}
