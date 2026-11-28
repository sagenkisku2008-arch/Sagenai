package com.example.data.repository

import android.content.Intent
import android.net.Uri
import com.example.data.local.LocalStorageStats
import com.example.data.local.LocalVideoStorageManager
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.local.VideoCreationDao
import com.example.data.model.GenerateTextRequest
import com.example.data.model.GenerationMode
import com.example.data.model.HealthResponse
import com.example.data.model.JobStatus
import com.example.data.model.VideoCreationEntity
import com.example.data.model.VideoDuration
import com.example.data.model.VideoResolution
import com.example.data.model.VideoStyle
import com.example.data.remote.DynamicBackendClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

sealed interface BackendHealthState {
    data object Checking : BackendHealthState
    data class Ready(val health: HealthResponse, val baseUrl: String) : BackendHealthState
    data class ModelUnavailable(val health: HealthResponse, val baseUrl: String) : BackendHealthState
    data class Offline(val reason: String, val baseUrl: String) : BackendHealthState
}

class VideoGenerationRepository(
    private val dao: VideoCreationDao,
    private val preferences: UserPreferencesRepository,
    private val backendClient: DynamicBackendClient,
    private val storageManager: LocalVideoStorageManager
) {
    val userSettings: Flow<UserSettings> = preferences.userSettingsFlow
    val allHistory: Flow<List<VideoCreationEntity>> = dao.observeAllHistory()
    val completedCreations: Flow<List<VideoCreationEntity>> = dao.observeCompletedCreations()
    val activeJobs: Flow<List<VideoCreationEntity>> = dao.observeActiveJobs()

    fun observeJob(jobId: String): Flow<VideoCreationEntity?> = dao.observeByJobId(jobId)

    suspend fun getCurrentSettings(): UserSettings = preferences.userSettingsFlow.first()

    suspend fun checkBackendHealth(overrideUrl: String? = null): BackendHealthState {
        val baseUrl = (overrideUrl ?: getCurrentSettings().backendBaseUrl).trim().trimEnd('/')
        return try {
            val service = backendClient.getService(baseUrl)
            val health = service.getHealth()
            if (health.modelConnected) {
                BackendHealthState.Ready(health = health, baseUrl = baseUrl)
            } else {
                BackendHealthState.ModelUnavailable(health = health, baseUrl = baseUrl)
            }
        } catch (t: Throwable) {
            BackendHealthState.Offline(
                reason = backendClient.translateError(t, baseUrl),
                baseUrl = baseUrl
            )
        }
    }

    suspend fun submitTextToVideo(
        prompt: String,
        style: VideoStyle,
        duration: VideoDuration,
        resolution: VideoResolution
    ): Result<VideoCreationEntity> {
        val settings = getCurrentSettings()
        val baseUrl = settings.backendBaseUrl
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a prompt describing your video."))
        }
        return try {
            val service = backendClient.getService(baseUrl)
            val response = service.generateTextVideo(
                GenerateTextRequest(
                    prompt = cleanPrompt,
                    style = style.apiValue,
                    durationSeconds = duration.seconds,
                    resolution = resolution.apiValue
                )
            )
            val entity = VideoCreationEntity(
                jobId = response.jobId,
                prompt = cleanPrompt,
                mode = GenerationMode.TEXT_TO_VIDEO.apiValue,
                style = style.apiValue,
                durationSeconds = duration.seconds,
                resolution = resolution.apiValue,
                status = response.status,
                progress = 5,
                currentStep = response.message.ifBlank { "Queued on FastAPI backend" },
                totalClips = (duration.seconds / 5).coerceAtLeast(1),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(entity)
            Result.success(entity)
        } catch (t: Throwable) {
            val errorMsg = backendClient.translateError(t, baseUrl)
            val failedEntity = VideoCreationEntity(
                jobId = "failed_${UUID.randomUUID().toString().take(8)}",
                prompt = cleanPrompt,
                mode = GenerationMode.TEXT_TO_VIDEO.apiValue,
                style = style.apiValue,
                durationSeconds = duration.seconds,
                resolution = resolution.apiValue,
                status = JobStatus.FAILED.apiValue,
                progress = 0,
                currentStep = "Submission failed",
                errorMessage = errorMsg,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(failedEntity)
            Result.failure(IllegalStateException(errorMsg))
        }
    }

    suspend fun submitImageToVideo(
        imageUri: Uri,
        prompt: String,
        style: VideoStyle,
        duration: VideoDuration,
        resolution: VideoResolution
    ): Result<VideoCreationEntity> {
        val settings = getCurrentSettings()
        val baseUrl = settings.backendBaseUrl
        val cleanPrompt = prompt.trim().ifBlank { "Smooth cinematic camera motion bringing this scene to life" }

        return try {
            val (imageBytes, mimeType) = storageManager.readUriBytes(imageUri)
            val extension = when {
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val imagePart = MultipartBody.Part.createFormData(
                name = "image",
                filename = "source_frame.$extension",
                body = imageBytes.toRequestBody(mimeType.toMediaType())
            )
            val textPlain = "text/plain".toMediaType()
            val service = backendClient.getService(baseUrl)
            val response = service.generateImageVideo(
                image = imagePart,
                prompt = cleanPrompt.toRequestBody(textPlain),
                style = style.apiValue.toRequestBody(textPlain),
                durationSeconds = duration.seconds.toString().toRequestBody(textPlain),
                resolution = resolution.apiValue.toRequestBody(textPlain)
            )
            val entity = VideoCreationEntity(
                jobId = response.jobId,
                prompt = cleanPrompt,
                mode = GenerationMode.IMAGE_TO_VIDEO.apiValue,
                style = style.apiValue,
                durationSeconds = duration.seconds,
                resolution = resolution.apiValue,
                status = response.status,
                progress = 5,
                currentStep = response.message.ifBlank { "Uploaded image • Queued on FastAPI backend" },
                totalClips = (duration.seconds / 5).coerceAtLeast(1),
                sourceImageUri = imageUri.toString(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(entity)
            Result.success(entity)
        } catch (t: Throwable) {
            val errorMsg = backendClient.translateError(t, baseUrl)
            val failedEntity = VideoCreationEntity(
                jobId = "failed_${UUID.randomUUID().toString().take(8)}",
                prompt = cleanPrompt,
                mode = GenerationMode.IMAGE_TO_VIDEO.apiValue,
                style = style.apiValue,
                durationSeconds = duration.seconds,
                resolution = resolution.apiValue,
                status = JobStatus.FAILED.apiValue,
                progress = 0,
                currentStep = "Image upload / submission failed",
                sourceImageUri = imageUri.toString(),
                errorMessage = errorMsg,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(failedEntity)
            Result.failure(IllegalStateException(errorMsg))
        }
    }

    suspend fun refreshJobStatus(jobId: String): Result<VideoCreationEntity> {
        val settings = getCurrentSettings()
        val baseUrl = settings.backendBaseUrl
        val existing = dao.getByJobId(jobId)
            ?: return Result.failure(IllegalStateException("Job not found locally."))

        return try {
            val service = backendClient.getService(baseUrl)
            val remote = service.getJobStatus(jobId)
            val resolvedVideoUrl = if (remote.status.equals(JobStatus.COMPLETED.apiValue, ignoreCase = true)) {
                backendClient.resolveVideoUrl(baseUrl, remote.videoUrl, jobId)
            } else {
                existing.remoteVideoUrl
            }

            var updated = existing.copy(
                status = remote.status,
                progress = remote.progress.coerceIn(0, 100),
                currentStep = remote.currentStep,
                clipsCompleted = remote.clipsCompleted,
                totalClips = remote.totalClips.coerceAtLeast(1),
                remoteVideoUrl = resolvedVideoUrl,
                modelName = remote.modelName ?: existing.modelName,
                errorMessage = remote.errorMessage,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(updated)

            // Auto-cache locally once generation finishes if enabled
            if (updated.jobStatusEnum == JobStatus.COMPLETED &&
                settings.autoDownloadCompleted &&
                updated.localFilePath.isNullOrBlank()
            ) {
                val cachedFile = cacheVideoLocally(updated.jobId).getOrNull()
                if (cachedFile != null) {
                    updated = updated.copy(localFilePath = cachedFile.absolutePath)
                }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(backendClient.translateError(t, baseUrl)))
        }
    }

    suspend fun cacheVideoLocally(jobId: String): Result<File> {
        val settings = getCurrentSettings()
        val baseUrl = settings.backendBaseUrl
        val existingFile = storageManager.getLocalVideoFile(jobId)
        if (existingFile.exists() && existingFile.length() > 0L) {
            dao.updateLocalFilePath(jobId, existingFile.absolutePath)
            return Result.success(existingFile)
        }
        return try {
            val service = backendClient.getService(baseUrl)
            val response = service.downloadVideo(jobId)
            if (!response.isSuccessful) {
                val code = response.code()
                return Result.failure(IllegalStateException("Video download failed (HTTP $code)."))
            }
            val body = response.body()
                ?: return Result.failure(IllegalStateException("Backend returned an empty video stream."))
            val savedFile = storageManager.saveResponseBodyToLocalFile(jobId, body)
            dao.updateLocalFilePath(jobId, savedFile.absolutePath)
            Result.success(savedFile)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(backendClient.translateError(t, baseUrl)))
        }
    }

    suspend fun downloadVideoToPhoneGallery(entity: VideoCreationEntity): Result<Uri> {
        return try {
            val localFile = if (!entity.localFilePath.isNullOrBlank() && File(entity.localFilePath).exists()) {
                File(entity.localFilePath)
            } else {
                cacheVideoLocally(entity.jobId).getOrThrow()
            }
            val galleryUri = storageManager.exportVideoToDeviceGallery(
                localFile = localFile,
                displayBaseName = "sagen_${entity.style}_${entity.durationSeconds}s"
            )
            dao.updateSavedToGalleryUri(entity.jobId, galleryUri.toString())
            Result.success(galleryUri)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun prepareShareIntent(entity: VideoCreationEntity): Result<Intent> {
        return try {
            val localFile = if (!entity.localFilePath.isNullOrBlank() && File(entity.localFilePath).exists()) {
                File(entity.localFilePath)
            } else {
                cacheVideoLocally(entity.jobId).getOrThrow()
            }
            Result.success(storageManager.buildShareIntent(localFile, entity.prompt))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deleteCreation(entity: VideoCreationEntity) {
        storageManager.deleteLocalVideo(entity.localFilePath)
        dao.deleteByJobId(entity.jobId)
    }

    suspend fun clearFailedJobs() {
        dao.deleteFailedJobs()
    }

    suspend fun getStorageStats(): LocalStorageStats = storageManager.calculateStorageStats()

    suspend fun updateBackendUrl(url: String) = preferences.updateBackendBaseUrl(url)
    suspend fun updateDefaultStyle(style: VideoStyle) = preferences.updateDefaultStyle(style)
    suspend fun updateDefaultDuration(duration: VideoDuration) = preferences.updateDefaultDuration(duration)
    suspend fun updateDefaultResolution(resolution: VideoResolution) = preferences.updateDefaultResolution(resolution)
    suspend fun updateAutoDownload(enabled: Boolean) = preferences.updateAutoDownload(enabled)
}
