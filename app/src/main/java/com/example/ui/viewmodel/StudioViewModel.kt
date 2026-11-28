package com.example.ui.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalStorageStats
import com.example.data.local.UserSettings
import com.example.data.model.GenerationMode
import com.example.data.model.JobStatus
import com.example.data.model.PromptSuggestion
import com.example.data.model.VideoCreationEntity
import com.example.data.model.VideoDuration
import com.example.data.model.VideoResolution
import com.example.data.model.VideoStyle
import com.example.data.repository.BackendHealthState
import com.example.data.repository.VideoGenerationRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class StudioFormState(
    val mode: GenerationMode = GenerationMode.TEXT_TO_VIDEO,
    val prompt: String = "",
    val selectedImageUri: Uri? = null,
    val selectedStyle: VideoStyle = VideoStyle.CINEMATIC,
    val selectedDuration: VideoDuration = VideoDuration.SEC_10,
    val selectedResolution: VideoResolution = VideoResolution.P720,
    val isSubmitting: Boolean = false,
    val activeTrackedJobId: String? = null,
    val downloadingJobIds: Set<String> = emptySet(),
    val lastSubmissionError: String? = null
)

sealed interface StudioUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : StudioUiEvent
    data class LaunchShareIntent(val intent: Intent) : StudioUiEvent
    data class OpenVideoPlayer(val jobId: String) : StudioUiEvent
}

class StudioViewModel(
    private val repository: VideoGenerationRepository
) : ViewModel() {

    private val _formState = MutableStateFlow(StudioFormState())
    val formState: StateFlow<StudioFormState> = _formState.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthState>(BackendHealthState.Checking)
    val backendHealth: StateFlow<BackendHealthState> = _backendHealth.asStateFlow()

    private val _storageStats = MutableStateFlow(LocalStorageStats())
    val storageStats: StateFlow<LocalStorageStats> = _storageStats.asStateFlow()

    private val _events = MutableSharedFlow<StudioUiEvent>()
    val events: SharedFlow<StudioUiEvent> = _events.asSharedFlow()

    val userSettings: StateFlow<UserSettings> = repository.userSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings()
    )

    val completedCreations: StateFlow<List<VideoCreationEntity>> =
        repository.completedCreations.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allHistory: StateFlow<List<VideoCreationEntity>> =
        repository.allHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val activeTrackedJob: StateFlow<VideoCreationEntity?> = combine(
        _formState,
        repository.allHistory
    ) { form, history ->
        val trackedId = form.activeTrackedJobId
        if (trackedId != null) {
            history.firstOrNull { it.jobId == trackedId }
        } else {
            history.firstOrNull { it.jobStatusEnum.isActive }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private var pollingJob: Job? = null
    private var initializedDefaults = false

    init {
        viewModelScope.launch {
            repository.userSettings.collect { settings ->
                if (!initializedDefaults) {
                    initializedDefaults = true
                    _formState.update {
                        it.copy(
                            selectedStyle = settings.defaultStyle,
                            selectedDuration = settings.defaultDuration,
                            selectedResolution = settings.defaultResolution
                        )
                    }
                }
            }
        }
        refreshBackendHealth()
        refreshStorageStats()
        resumeAnyActiveJobs()
    }

    fun observeJobById(jobId: String): StateFlow<VideoCreationEntity?> =
        repository.observeJob(jobId).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    fun refreshBackendHealth(overrideUrl: String? = null) {
        viewModelScope.launch {
            _backendHealth.value = BackendHealthState.Checking
            _backendHealth.value = repository.checkBackendHealth(overrideUrl)
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun setGenerationMode(mode: GenerationMode) {
        _formState.update { it.copy(mode = mode, lastSubmissionError = null) }
    }

    fun updatePrompt(prompt: String) {
        _formState.update { it.copy(prompt = prompt, lastSubmissionError = null) }
    }

    fun setSelectedImageUri(uri: Uri?) {
        _formState.update {
            it.copy(
                selectedImageUri = uri,
                mode = if (uri != null) GenerationMode.IMAGE_TO_VIDEO else it.mode,
                lastSubmissionError = null
            )
        }
    }

    fun selectStyle(style: VideoStyle) {
        _formState.update { it.copy(selectedStyle = style) }
    }

    fun selectDuration(duration: VideoDuration) {
        _formState.update { it.copy(selectedDuration = duration) }
    }

    fun selectResolution(resolution: VideoResolution) {
        _formState.update { it.copy(selectedResolution = resolution) }
    }

    fun applyPromptSuggestion(suggestion: PromptSuggestion) {
        _formState.update {
            it.copy(
                prompt = suggestion.prompt,
                selectedStyle = suggestion.recommendedStyle,
                selectedDuration = suggestion.recommendedDuration,
                lastSubmissionError = null
            )
        }
    }

    fun reuseHistoryItem(item: VideoCreationEntity) {
        _formState.update {
            it.copy(
                mode = item.modeEnum,
                prompt = item.prompt,
                selectedStyle = item.styleEnum,
                selectedDuration = VideoDuration.fromSeconds(item.durationSeconds),
                selectedResolution = item.resolutionEnum,
                selectedImageUri = item.sourceImageUri?.let { uriStr -> Uri.parse(uriStr) },
                lastSubmissionError = null
            )
        }
        emitMessage("Loaded parameters into Studio")
    }

    fun dismissTrackedJob() {
        _formState.update { it.copy(activeTrackedJobId = null, lastSubmissionError = null) }
    }

    fun generateVideo() {
        val current = _formState.value
        if (current.isSubmitting) return

        if (current.mode == GenerationMode.TEXT_TO_VIDEO && current.prompt.isBlank()) {
            _formState.update { it.copy(lastSubmissionError = "Enter a text prompt to generate a video.") }
            return
        }
        if (current.mode == GenerationMode.IMAGE_TO_VIDEO && current.selectedImageUri == null) {
            _formState.update { it.copy(lastSubmissionError = "Select an image to animate first.") }
            return
        }

        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, lastSubmissionError = null) }
            val result = when (current.mode) {
                GenerationMode.TEXT_TO_VIDEO -> repository.submitTextToVideo(
                    prompt = current.prompt,
                    style = current.selectedStyle,
                    duration = current.selectedDuration,
                    resolution = current.selectedResolution
                )
                GenerationMode.IMAGE_TO_VIDEO -> repository.submitImageToVideo(
                    imageUri = current.selectedImageUri!!,
                    prompt = current.prompt,
                    style = current.selectedStyle,
                    duration = current.selectedDuration,
                    resolution = current.selectedResolution
                )
            }

            result.onSuccess { createdJob ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        activeTrackedJobId = createdJob.jobId,
                        lastSubmissionError = null
                    )
                }
                emitMessage("Generation job started (${createdJob.durationSeconds}s • ${createdJob.resolution})")
                startPollingJob(createdJob.jobId)
            }.onFailure { err ->
                val errorText = err.message ?: "Failed to start video generation."
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        lastSubmissionError = errorText
                    )
                }
                emitMessage(errorText, isError = true)
                refreshBackendHealth()
            }
        }
    }

    fun retryJob(entity: VideoCreationEntity) {
        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, lastSubmissionError = null) }
            val result = if (entity.modeEnum == GenerationMode.IMAGE_TO_VIDEO && !entity.sourceImageUri.isNullOrBlank()) {
                repository.submitImageToVideo(
                    imageUri = Uri.parse(entity.sourceImageUri),
                    prompt = entity.prompt,
                    style = entity.styleEnum,
                    duration = VideoDuration.fromSeconds(entity.durationSeconds),
                    resolution = entity.resolutionEnum
                )
            } else {
                repository.submitTextToVideo(
                    prompt = entity.prompt,
                    style = entity.styleEnum,
                    duration = VideoDuration.fromSeconds(entity.durationSeconds),
                    resolution = entity.resolutionEnum
                )
            }

            result.onSuccess { newJob ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        activeTrackedJobId = newJob.jobId,
                        lastSubmissionError = null
                    )
                }
                emitMessage("Retrying generation job…")
                startPollingJob(newJob.jobId)
            }.onFailure { err ->
                val msg = err.message ?: "Retry failed."
                _formState.update { it.copy(isSubmitting = false, lastSubmissionError = msg) }
                emitMessage(msg, isError = true)
            }
        }
    }

    fun downloadVideoToGallery(entity: VideoCreationEntity) {
        if (entity.jobId in _formState.value.downloadingJobIds) return
        viewModelScope.launch {
            _formState.update { it.copy(downloadingJobIds = it.downloadingJobIds + entity.jobId) }
            val result = repository.downloadVideoToPhoneGallery(entity)
            _formState.update { it.copy(downloadingJobIds = it.downloadingJobIds - entity.jobId) }
            result.onSuccess {
                refreshStorageStats()
                emitMessage("Saved video to Movies/SagenAIVideo")
            }.onFailure { err ->
                emitMessage(err.message ?: "Failed to download video.", isError = true)
            }
        }
    }

    fun shareVideo(entity: VideoCreationEntity) {
        viewModelScope.launch {
            _formState.update { it.copy(downloadingJobIds = it.downloadingJobIds + entity.jobId) }
            val result = repository.prepareShareIntent(entity)
            _formState.update { it.copy(downloadingJobIds = it.downloadingJobIds - entity.jobId) }
            result.onSuccess { shareIntent ->
                refreshStorageStats()
                _events.emit(StudioUiEvent.LaunchShareIntent(shareIntent))
            }.onFailure { err ->
                emitMessage(err.message ?: "Unable to prepare video for sharing.", isError = true)
            }
        }
    }

    fun deleteCreation(entity: VideoCreationEntity) {
        viewModelScope.launch {
            repository.deleteCreation(entity)
            if (_formState.value.activeTrackedJobId == entity.jobId) {
                _formState.update { it.copy(activeTrackedJobId = null) }
            }
            refreshStorageStats()
            emitMessage("Removed video record")
        }
    }

    fun clearFailedJobs() {
        viewModelScope.launch {
            repository.clearFailedJobs()
            emitMessage("Cleared failed generation logs")
        }
    }

    fun saveBackendUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            emitMessage("URL must start with http:// or https://", isError = true)
            return
        }
        viewModelScope.launch {
            repository.updateBackendUrl(trimmed)
            refreshBackendHealth(trimmed)
            emitMessage("Backend URL saved. Testing health…")
        }
    }

    fun updateDefaultStyle(style: VideoStyle) {
        viewModelScope.launch {
            repository.updateDefaultStyle(style)
            _formState.update { it.copy(selectedStyle = style) }
        }
    }

    fun updateDefaultDuration(duration: VideoDuration) {
        viewModelScope.launch {
            repository.updateDefaultDuration(duration)
            _formState.update { it.copy(selectedDuration = duration) }
        }
    }

    fun updateDefaultResolution(resolution: VideoResolution) {
        viewModelScope.launch {
            repository.updateDefaultResolution(resolution)
            _formState.update { it.copy(selectedResolution = resolution) }
        }
    }

    fun updateAutoDownload(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutoDownload(enabled)
        }
    }

    private fun resumeAnyActiveJobs() {
        viewModelScope.launch {
            repository.activeJobs.collect { activeList ->
                val latest = activeList.firstOrNull()
                if (latest != null && pollingJob?.isActive != true) {
                    _formState.update { it.copy(activeTrackedJobId = latest.jobId) }
                    startPollingJob(latest.jobId)
                }
            }
        }
    }

    private fun startPollingJob(jobId: String) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var consecutiveErrors = 0
            while (isActive) {
                delay(2_000L)
                val result = repository.refreshJobStatus(jobId)
                if (result.isSuccess) {
                    consecutiveErrors = 0
                    val updated = result.getOrThrow()
                    if (updated.jobStatusEnum == JobStatus.COMPLETED) {
                        refreshStorageStats()
                        emitMessage("Video ready! Tap Watch Video to play.")
                        break
                    } else if (updated.jobStatusEnum == JobStatus.FAILED) {
                        emitMessage(
                            updated.errorMessage ?: "Video generation failed on backend.",
                            isError = true
                        )
                        break
                    }
                } else {
                    consecutiveErrors++
                    if (consecutiveErrors >= 5) {
                        emitMessage(
                            result.exceptionOrNull()?.message
                                ?: "Lost connection to backend while polling job status.",
                            isError = true
                        )
                        refreshBackendHealth()
                        break
                    }
                }
            }
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(StudioUiEvent.ShowMessage(message, isError))
        }
    }

    class Factory(private val repository: VideoGenerationRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(StudioViewModel::class.java)) {
                return StudioViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
