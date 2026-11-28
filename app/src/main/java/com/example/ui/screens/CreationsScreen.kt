package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GenerationMode
import com.example.data.model.VideoCreationEntity
import com.example.ui.components.EmptyCreationsCard
import com.example.ui.components.VideoCreationCard
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleBright

private enum class CreationsFilter(val label: String) {
    ALL("All"),
    TEXT_TO_VIDEO("Text to Video"),
    IMAGE_TO_VIDEO("Image to Video")
}

@Composable
fun CreationsScreen(
    creations: List<VideoCreationEntity>,
    downloadingJobIds: Set<String>,
    onPlayVideo: (String) -> Unit,
    onDownloadVideo: (VideoCreationEntity) -> Unit,
    onShareVideo: (VideoCreationEntity) -> Unit,
    onDeleteVideo: (VideoCreationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(CreationsFilter.ALL) }

    val filtered = remember(creations, selectedFilter) {
        when (selectedFilter) {
            CreationsFilter.ALL -> creations
            CreationsFilter.TEXT_TO_VIDEO -> creations.filter { it.modeEnum == GenerationMode.TEXT_TO_VIDEO }
            CreationsFilter.IMAGE_TO_VIDEO -> creations.filter { it.modeEnum == GenerationMode.IMAGE_TO_VIDEO }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.section_my_creations),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${creations.size} generated video${if (creations.size == 1) "" else "s"} stored in your library",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CreationsFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = NeonPurpleBright
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedFilter == filter,
                                selectedBorderColor = NeonPurple
                            ),
                            modifier = Modifier.testTag("creations_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyCreationsCard(
                        title = stringResource(R.string.empty_creations_title),
                        body = stringResource(R.string.empty_creations_body)
                    )
                }
            } else {
                items(filtered, key = { it.jobId }) { item ->
                    VideoCreationCard(
                        item = item,
                        isDownloading = item.jobId in downloadingJobIds,
                        onPlay = { onPlayVideo(item.jobId) },
                        onDownload = { onDownloadVideo(item) },
                        onShare = { onShareVideo(item) },
                        onDelete = { onDeleteVideo(item) }
                    )
                }
            }
        }
    }
}
