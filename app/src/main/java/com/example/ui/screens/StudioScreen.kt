package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GenerationMode
import com.example.data.model.PromptSuggestionsCatalog
import com.example.data.model.VideoCreationEntity
import com.example.data.model.VideoDuration
import com.example.data.model.VideoResolution
import com.example.data.model.VideoStyle
import com.example.data.repository.BackendHealthState
import com.example.ui.components.ActiveJobPipelineCard
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EmptyCreationsCard
import com.example.ui.components.SagenBrandHeader
import com.example.ui.components.VideoCreationCard
import com.example.ui.components.styleAccentColor
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDeep
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleBright
import com.example.ui.theme.NeonPurpleDeep
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusEmerald
import com.example.ui.viewmodel.StudioFormState

@Composable
fun StudioScreen(
    formState: StudioFormState,
    backendHealth: BackendHealthState,
    activeJob: VideoCreationEntity?,
    recentCreations: List<VideoCreationEntity>,
    onModeChange: (GenerationMode) -> Unit,
    onPromptChange: (String) -> Unit,
    onImageSelected: (android.net.Uri?) -> Unit,
    onStyleSelect: (VideoStyle) -> Unit,
    onDurationSelect: (VideoDuration) -> Unit,
    onResolutionSelect: (VideoResolution) -> Unit,
    onApplySuggestion: (com.example.data.model.PromptSuggestion) -> Unit,
    onGenerateClick: () -> Unit,
    onRefreshHealth: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCreations: () -> Unit,
    onWatchVideo: (String) -> Unit,
    onRetryJob: (VideoCreationEntity) -> Unit,
    onDismissActiveJob: () -> Unit,
    onDownloadVideo: (VideoCreationEntity) -> Unit,
    onShareVideo: (VideoCreationEntity) -> Unit,
    onDeleteVideo: (VideoCreationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImageSelected(uri)
        }
    }

    val supportedResolutions: Set<String> = when (backendHealth) {
        is BackendHealthState.Ready -> backendHealth.health.supportedResolutions
            .map { it.lowercase() }
            .toSet()
        is BackendHealthState.ModelUnavailable -> backendHealth.health.supportedResolutions
            .map { it.lowercase() }
            .toSet()
        else -> emptySet()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle atmospheric hero art fading into obsidian background
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero_1795905886190),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.28f,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SagenBrandHeader(
                    backendHealth = backendHealth,
                    onStatusClick = onOpenSettings,
                    onRefreshClick = onRefreshHealth
                )
            }

            item {
                BackendStatusBanner(
                    healthState = backendHealth,
                    onRetry = onRefreshHealth,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (activeJob != null) {
                item {
                    ActiveJobPipelineCard(
                        job = activeJob,
                        onWatchVideo = onWatchVideo,
                        onRetry = onRetryJob,
                        onDismiss = onDismissActiveJob,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // CREATE VIDEO SECTION
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                NeonPurple.copy(alpha = 0.42f),
                                MaterialTheme.colorScheme.outlineVariant,
                                ElectricBlue.copy(alpha = 0.35f)
                            )
                        )
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("create_video_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MovieCreation,
                                    contentDescription = null,
                                    tint = NeonPurpleBright,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = stringResource(R.string.section_create_video),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (backendHealth is BackendHealthState.Ready) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = backendHealth.health.activeModel?.substringAfterLast("/") ?: "Model Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Mode Toggle: Text to Video | Image to Video
                        GenerationModeToggle(
                            selectedMode = formState.mode,
                            onModeSelected = onModeChange
                        )

                        // Image Upload Section (always accessible via button, expanded in Image-to-Video)
                        AnimatedVisibility(
                            visible = formState.mode == GenerationMode.IMAGE_TO_VIDEO || formState.selectedImageUri != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            ImageUploadSection(
                                selectedUri = formState.selectedImageUri,
                                onPickImage = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemoveImage = { onImageSelected(null) }
                            )
                        }

                        if (formState.mode == GenerationMode.TEXT_TO_VIDEO && formState.selectedImageUri == null) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_image_quick_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Upload Image to Animate (Image-to-Video)",
                                    color = ElectricBlue,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        // Prompt Input
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (formState.mode == GenerationMode.IMAGE_TO_VIDEO) {
                                        "Motion & Camera Prompt (Optional)"
                                    } else {
                                        stringResource(R.string.prompt_label)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formState.prompt.length}/500",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedTextField(
                                value = formState.prompt,
                                onValueChange = { if (it.length <= 500) onPromptChange(it) },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.prompt_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                },
                                minLines = 3,
                                maxLines = 5,
                                shape = MaterialTheme.shapes.medium,
                                trailingIcon = {
                                    if (formState.prompt.isNotEmpty()) {
                                        IconButton(onClick = { onPromptChange("") }) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear prompt",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonPurple,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_input")
                            )
                        }

                        // Prompt Suggestions
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TipsAndUpdates,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.prompt_suggestions_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(PromptSuggestionsCatalog.suggestions) { suggestion ->
                                    Surface(
                                        onClick = { onApplySuggestion(suggestion) },
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.testTag("suggestion_${suggestion.title}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = styleAccentColor(suggestion.recommendedStyle),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = suggestion.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // AI Video Style Selection (7 Styles)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.style_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(VideoStyle.entries) { style ->
                                    StyleOptionCard(
                                        style = style,
                                        selected = formState.selectedStyle == style,
                                        onClick = { onStyleSelect(style) }
                                    )
                                }
                            }
                        }

                        // Duration Selection (5, 10, 15, 30, 60s)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = NeonPurpleBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.duration_section_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = formState.selectedDuration.clipHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VideoDuration.entries.forEach { duration ->
                                    val selected = formState.selectedDuration == duration
                                    Surface(
                                        onClick = { onDurationSelect(duration) },
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLowest
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) NeonPurple else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("duration_${duration.seconds}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = duration.shortLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    NeonPurpleBright
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Resolution Selection (480p, 720p, 1080p)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hd,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.resolution_section_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VideoResolution.entries.forEach { res ->
                                    val selected = formState.selectedResolution == res
                                    val isBackendSupported = supportedResolutions.isEmpty() ||
                                        supportedResolutions.contains(res.apiValue.lowercase())

                                    Surface(
                                        onClick = { onResolutionSelect(res) },
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLowest
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) ElectricBlue else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("resolution_${res.apiValue}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = res.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    ElectricBlue
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = if (!isBackendSupported) "Upscaled" else res.pixelSize,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Inline submission validation / backend error
                        if (!formState.lastSubmissionError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.5f)),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("submission_error_banner")
                            ) {
                                Text(
                                    text = formState.lastSubmissionError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusCoral,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Primary Generate Video Gradient Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(NeonPurpleDeep, NeonPurple, ElectricBlueDeep, ElectricBlue)
                                    )
                                )
                        ) {
                            Button(
                                onClick = onGenerateClick,
                                enabled = !formState.isSubmitting,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("generate_video_button")
                            ) {
                                if (formState.isSubmitting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.generating_video_cta),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.generate_video_cta),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MY CREATIONS SECTION ON HOME SCREEN
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.section_my_creations),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (recentCreations.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenCreations,
                            modifier = Modifier.testTag("home_see_all_creations")
                        ) {
                            Text(
                                text = stringResource(R.string.see_all),
                                color = ElectricBlue,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (recentCreations.isEmpty()) {
                item {
                    EmptyCreationsCard(
                        title = stringResource(R.string.empty_creations_title),
                        body = stringResource(R.string.empty_creations_body),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(recentCreations.take(3), key = { it.jobId }) { creation ->
                    VideoCreationCard(
                        item = creation,
                        isDownloading = creation.jobId in formState.downloadingJobIds,
                        onPlay = { onWatchVideo(creation.jobId) },
                        onDownload = { onDownloadVideo(creation) },
                        onShare = { onShareVideo(creation) },
                        onDelete = { onDeleteVideo(creation) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GenerationModeToggle(
    selectedMode: GenerationMode,
    onModeSelected: (GenerationMode) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GenerationMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val bgModifier = if (isSelected) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(NeonPurpleDeep, ElectricBlueDeep)),
                        shape = RoundedCornerShape(14.dp)
                    )
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .then(bgModifier)
                        .clickable { onModeSelected(mode) }
                        .testTag("mode_${mode.apiValue}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == GenerationMode.TEXT_TO_VIDEO) {
                                Icons.Default.TextFields
                            } else {
                                Icons.Default.Image
                            },
                            contentDescription = null,
                            tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageUploadSection(
    selectedUri: android.net.Uri?,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit
) {
    if (selectedUri == null) {
        Surface(
            onClick = onPickImage,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_upload_dropzone")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.upload_image_title),
                            tint = ElectricBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.upload_image_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.upload_image_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(MaterialTheme.shapes.medium)
                .border(1.5.dp, ElectricBlue.copy(alpha = 0.7f), MaterialTheme.shapes.medium)
        ) {
            AsyncImage(
                model = selectedUri,
                contentDescription = stringResource(R.string.cd_selected_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickImage,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("change_image_button")
                ) {
                    Text(
                        text = stringResource(R.string.change_image),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onRemoveImage,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("remove_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.remove_image),
                        tint = StatusCoral
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleOptionCard(
    style: VideoStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = styleAccentColor(style)
    Surface(
        onClick = onClick,
        color = if (selected) {
            accent.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .width(120.dp)
            .testTag("style_${style.apiValue}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = styleIcon(style),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = style.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun styleIcon(style: VideoStyle): ImageVector = when (style) {
    VideoStyle.REALISTIC -> Icons.Default.CameraAlt
    VideoStyle.CINEMATIC -> Icons.Default.Theaters
    VideoStyle.ANIME -> Icons.Default.Brush
    VideoStyle.CARTOON_3D -> Icons.Default.SmartToy
    VideoStyle.FANTASY -> Icons.Default.AutoAwesome
    VideoStyle.NATURE -> Icons.Default.Forest
    VideoStyle.DOCUMENTARY -> Icons.Default.VideoCameraBack
}
