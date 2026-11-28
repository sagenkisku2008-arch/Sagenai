package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GenerateTextRequest(
    @Json(name = "prompt") val prompt: String,
    @Json(name = "style") val style: String,
    @Json(name = "duration_seconds") val durationSeconds: Int,
    @Json(name = "resolution") val resolution: String,
    @Json(name = "seed") val seed: Int? = null
)

@JsonClass(generateAdapter = true)
data class GenerateJobResponse(
    @Json(name = "job_id") val jobId: String,
    @Json(name = "status") val status: String,
    @Json(name = "message") val message: String,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class JobStatusResponse(
    @Json(name = "job_id") val jobId: String,
    @Json(name = "status") val status: String,
    @Json(name = "progress") val progress: Int = 0,
    @Json(name = "current_step") val currentStep: String = "",
    @Json(name = "clips_completed") val clipsCompleted: Int = 0,
    @Json(name = "total_clips") val totalClips: Int = 1,
    @Json(name = "video_url") val videoUrl: String? = null,
    @Json(name = "error_message") val errorMessage: String? = null,
    @Json(name = "model_name") val modelName: String? = null,
    @Json(name = "duration_seconds") val durationSeconds: Int = 5,
    @Json(name = "resolution") val resolution: String = "720p",
    @Json(name = "style") val style: String = "cinematic"
)

@JsonClass(generateAdapter = true)
data class HealthResponse(
    @Json(name = "status") val status: String,
    @Json(name = "model_connected") val modelConnected: Boolean,
    @Json(name = "active_model") val activeModel: String? = null,
    @Json(name = "supports_image_to_video") val supportsImageToVideo: Boolean = false,
    @Json(name = "supported_resolutions") val supportedResolutions: List<String> = emptyList(),
    @Json(name = "ffmpeg_available") val ffmpegAvailable: Boolean = false,
    @Json(name = "device") val device: String = "unknown",
    @Json(name = "max_duration_seconds") val maxDurationSeconds: Int = 60,
    @Json(name = "message") val message: String = ""
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    @Json(name = "detail") val detail: String? = null
)
