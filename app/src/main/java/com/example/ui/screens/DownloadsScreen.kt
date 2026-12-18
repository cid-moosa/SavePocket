package com.example.ui.screens

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn as AndroidOptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.SavePocketApplication
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.DownloadsFilter
import com.example.data.FfmpegMode
import com.example.data.MediaCategory
import com.example.data.PreferredPlayerMode
import com.example.engine.StorageExporter
import com.example.engine.TransferTelemetry
import com.example.ui.DownloadsUiState
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.SavePocketCard
import com.example.ui.theme.LocalSavePocketColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    downloadFolder: String,
    bottomContentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
    onToggleSearch: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onToggleShowMoreQueue: () -> Unit,
    onSelectFilter: (DownloadsFilter) -> Unit,
    onTogglePauseResumeRetry: (DownloadEntity) -> Unit,
    onCancelActiveDownload: (DownloadEntity) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onConvertItem: (DownloadEntity) -> Unit,
    onClosePlayer: () -> Unit,
    onDeleteSavedItem: (DownloadEntity) -> Unit,
    onUndoDelete: () -> Unit,
    onDismissUndo: () -> Unit = {},
    onCancelQueuedItem: (DownloadEntity) -> Unit = {},
    onDismissUndoDelete: () -> Unit = {},
    preferredPlayerMode: PreferredPlayerMode = PreferredPlayerMode.INTERNAL,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val storageExporter = remember(context) {
        (context.applicationContext as? SavePocketApplication)?.storageExporter
            ?: StorageExporter(context)
    }
    var externalActionError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .nestedScroll(nestedScrollConnection)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 24.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 28.dp
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header + Plain-English Storage Summary + Search Toggle
        item(key = "downloads_header") {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.downloads_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.savedDownloads.isEmpty()) {
                                stringResource(R.string.downloads_storage_empty)
                            } else {
                                stringResource(
                                    R.string.downloads_storage_summary,
                                    state.savedDownloads.size,
                                    state.totalSavedStorageLabel
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("saved_storage_summary")
                        )
                    }

                    Surface(
                        onClick = onToggleSearch,
                        shape = CircleShape,
                        color = if (state.isSearchOpen) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (state.isSearchOpen) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("downloads_search_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isSearchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.downloads_search_cd),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.isSearchOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(LocalSavePocketColors.current.cardContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.downloads_search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChanged,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("downloads_search_input")
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChanged("") },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("downloads_clear_search")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.downloads_clear_search_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Downloading Now Section
        if (state.activeDownload != null || state.queuedDownloads.isNotEmpty()) {
            item(key = "downloading_now_section") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeHasFfmpeg = state.activeDownload?.ffmpegEnabled == true ||
                            state.activeDownload?.downloadStatus in listOf(
                                DownloadStatus.REMUXING,
                                DownloadStatus.TRANSCODING,
                                DownloadStatus.CLEANING_UP
                            )
                        Text(
                            text = if (activeHasFfmpeg) {
                                stringResource(R.string.downloads_processing_heading)
                            } else {
                                stringResource(R.string.downloads_now_heading)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (state.queuedDownloads.isNotEmpty()) {
                            Surface(
                                onClick = onToggleShowMoreQueue,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("show_more_queue_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (state.showMoreQueue) {
                                            stringResource(R.string.downloads_show_less)
                                        } else {
                                            stringResource(
                                                R.string.downloads_show_more,
                                                state.queuedDownloads.size
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Icon(
                                        imageVector = if (state.showMoreQueue) {
                                            Icons.Outlined.ExpandLess
                                        } else {
                                            Icons.Outlined.ExpandMore
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    state.activeDownload?.let { active ->
                        ActiveDownloadCard(
                            item = active,
                            telemetry = state.transferTelemetry[active.id],
                            onTogglePauseResumeRetry = { onTogglePauseResumeRetry(active) },
                            onCancel = { onCancelActiveDownload(active) }
                        )
                    }
                }
            }

            if (state.showMoreQueue && state.queuedDownloads.isNotEmpty()) {
                items(
                    items = state.queuedDownloads,
                    key = { "queued_${it.id}" }
                ) { queued ->
                    Box(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        QueuedDownloadCard(
                            item = queued,
                            onCancel = { onCancelQueuedItem(queued) }
                        )
                    }
                }
            }
        }

        // Saved Videos & Audio Header + Horizontally Scrollable Filter Pills
        item(key = "saved_header_and_filters") {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.downloads_saved_heading),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPill(
                        label = stringResource(R.string.downloads_filter_all),
                        selected = state.selectedFilter == DownloadsFilter.ALL,
                        onClick = { onSelectFilter(DownloadsFilter.ALL) },
                        testTagName = "filter_pill_all"
                    )
                    FilterPill(
                        label = stringResource(R.string.downloads_filter_videos),
                        selected = state.selectedFilter == DownloadsFilter.VIDEO,
                        onClick = { onSelectFilter(DownloadsFilter.VIDEO) },
                        testTagName = "filter_pill_video"
                    )
                    FilterPill(
                        label = stringResource(R.string.downloads_filter_audio),
                        selected = state.selectedFilter == DownloadsFilter.AUDIO,
                        onClick = { onSelectFilter(DownloadsFilter.AUDIO) },
                        testTagName = "filter_pill_audio"
                    )
                }
            }
        }

        // External player error banner (when no compatible external player is installed)
        if (!externalActionError.isNullOrBlank()) {
            item(key = "external_action_error_banner") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("external_player_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = externalActionError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { externalActionError = null }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.close),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Undo Deletion Bar
        if (state.recentlyDeletedItem != null) {
            item(key = "undo_delete_bar") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.downloads_deleted_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onUndoDelete,
                                modifier = Modifier.testTag("undo_delete_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.downloads_undo),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    onDismissUndo()
                                    onDismissUndoDelete()
                                },
                                modifier = Modifier.testTag("dismiss_undo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved Media Items or Friendly Empty State
        val visibleItems = state.filteredSavedDownloads
        if (visibleItems.isEmpty()) {
            item(key = "empty_saved_state") {
                val isSearchFiltered = state.searchQuery.isNotBlank()
                SavePocketCard(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSearchFiltered) {
                                Icons.Outlined.SearchOff
                            } else {
                                Icons.Outlined.DownloadDone
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isSearchFiltered) {
                                stringResource(R.string.downloads_search_empty_title)
                            } else {
                                stringResource(R.string.downloads_empty_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isSearchFiltered) {
                                stringResource(R.string.downloads_search_empty_subtitle)
                            } else {
                                stringResource(R.string.downloads_empty_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(items = visibleItems, key = { it.id }) { savedItem ->
                Box(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    SavedMediaCard(
                        item = savedItem,
                        onPlay = {
                            externalActionError = null
                            if (preferredPlayerMode == PreferredPlayerMode.EXTERNAL) {
                                val result = storageExporter.openInExternalPlayer(context, savedItem)
                                if (result.isFailure) {
                                    onPlayItem(savedItem)
                                }
                            } else {
                                onPlayItem(savedItem)
                            }
                        },
                        onOpenExternal = {
                            externalActionError = null
                            val result = storageExporter.openInExternalPlayer(context, savedItem)
                            if (result.isFailure) {
                                externalActionError = result.exceptionOrNull()?.message
                                    ?: "No external player app found for this file."
                            }
                        },
                        onConvert = { onConvertItem(savedItem) },
                        onDelete = { onDeleteSavedItem(savedItem) }
                    )
                }
            }
        }
    }

    // Scrollable In-app Media Player Bottom Sheet
    state.playingItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onClosePlayer,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            OfflineMediaPlayerSheet(
                item = item,
                downloadFolder = downloadFolder,
                onDeleteMissingItem = {
                    onDeleteSavedItem(item)
                    onClosePlayer()
                },
                onClose = onClosePlayer
            )
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    item: DownloadEntity,
    telemetry: TransferTelemetry?,
    onTogglePauseResumeRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val status = item.downloadStatus
    val animatedProgress by animateFloatAsState(
        targetValue = (item.progress.coerceIn(0, 100) / 100f),
        label = "downloadProgressBar"
    )
    val barColor by animateColorAsState(
        targetValue = when (status) {
            DownloadStatus.PAUSED -> MaterialTheme.colorScheme.outline
            DownloadStatus.WAITING_FOR_WIFI -> MaterialTheme.colorScheme.secondary
            DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
            DownloadStatus.REMUXING,
            DownloadStatus.TRANSCODING,
            DownloadStatus.CLEANING_UP -> LocalSavePocketColors.current.success
            else -> MaterialTheme.colorScheme.primary
        },
        label = "activeDownloadBarColor"
    )

    val actionIcon = when (status) {
        DownloadStatus.DOWNLOADING,
        DownloadStatus.REMUXING,
        DownloadStatus.TRANSCODING,
        DownloadStatus.WAITING_FOR_WIFI -> Icons.Outlined.Pause
        DownloadStatus.PAUSED -> Icons.Filled.PlayArrow
        DownloadStatus.FAILED -> Icons.Outlined.Refresh
        else -> Icons.Outlined.Pause
    }
    val actionDesc = when (status) {
        DownloadStatus.PAUSED -> stringResource(R.string.downloads_resume_cd)
        DownloadStatus.FAILED -> stringResource(R.string.downloads_retry_cd)
        else -> stringResource(R.string.downloads_pause_cd)
    }
    val telemetrySummary = listOfNotNull(
        telemetry?.detailText?.takeIf { it.isNotBlank() },
        telemetry?.speedText?.takeIf { it.isNotBlank() },
        telemetry?.etaText?.takeIf { it.isNotBlank() }?.let { "ETA $it" }
    ).joinToString(" · ")

    val statusSubtitle = when (status) {
        DownloadStatus.PAUSED -> stringResource(R.string.downloads_status_paused)
        DownloadStatus.WAITING_FOR_WIFI -> "Connecting on best available network…"
        DownloadStatus.FAILED -> item.errorMessage?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.downloads_status_failed)
        DownloadStatus.REMUXING -> {
            val base = stringResource(R.string.downloads_status_remuxing, item.targetContainer)
            if (telemetrySummary.isNotBlank()) "$base · $telemetrySummary" else base
        }
        DownloadStatus.TRANSCODING -> {
            val base = stringResource(
                R.string.downloads_status_transcoding,
                item.ffmpegSummary.ifBlank { item.targetContainer }
            )
            if (telemetrySummary.isNotBlank()) "$base · $telemetrySummary" else base
        }
        DownloadStatus.CLEANING_UP -> {
            val base = stringResource(R.string.downloads_status_cleaning, item.targetContainer)
            if (telemetrySummary.isNotBlank()) "$base · $telemetrySummary" else base
        }
        else -> when {
            telemetrySummary.isNotBlank() -> telemetrySummary
            item.ffmpegEnabled -> "Downloading · Then FFmpeg → ${item.ffmpegSummary.ifBlank { item.targetContainer }}"
            else -> "Saving ${item.formatLabel} · ${item.sizeLabel}"
        }
    }

    val showPipelineStages = item.ffmpegEnabled ||
        status == DownloadStatus.REMUXING ||
        status == DownloadStatus.TRANSCODING ||
        status == DownloadStatus.CLEANING_UP

    SavePocketCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_download_card"),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MediaThumbnail(
                    imageUrl = item.thumbnailUrl,
                    contentDescription = item.title,
                    isAudio = item.mediaCategory == MediaCategory.AUDIO,
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        val networkLabel = telemetry?.networkLabel?.takeIf { it.isNotBlank() }
                        if (networkLabel != null && status.isProcessingActive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .testTag("active_network_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (networkLabel.equals("Wi-Fi", ignoreCase = true)) {
                                        Icon(
                                            imageVector = Icons.Outlined.Wifi,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = networkLabel,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${item.progress}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = barColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }

                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (status == DownloadStatus.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showPipelineStages) {
                val activeStageIndex = when (status) {
                    DownloadStatus.DOWNLOADING -> 0
                    DownloadStatus.REMUXING,
                    DownloadStatus.TRANSCODING -> 1
                    DownloadStatus.CLEANING_UP -> 2
                    else -> 0
                }
                val convertLabel = if (item.parsedFfmpegMode == FfmpegMode.REMUX) {
                    stringResource(R.string.downloads_stage_remux)
                } else {
                    stringResource(R.string.downloads_stage_transcode)
                }
                val stages = buildList {
                    add(stringResource(R.string.downloads_stage_download))
                    add(convertLabel)
                    if (item.removeOriginalAfterConvert) {
                        add(stringResource(R.string.downloads_stage_cleanup))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stages.forEachIndexed { idx, label ->
                        val isCurrent = idx == activeStageIndex
                        val isDone = idx < activeStageIndex
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                isDone -> LocalSavePocketColors.current.successContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = when {
                                isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                                isDone -> LocalSavePocketColors.current.onSuccessContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onTogglePauseResumeRetry,
                    enabled = status != DownloadStatus.CLEANING_UP,
                    shape = CircleShape,
                    color = if (status.isProcessingActive) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (status.isProcessingActive) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pause_resume_download_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = actionDesc,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (status) {
                                DownloadStatus.PAUSED -> "Resume"
                                DownloadStatus.FAILED -> "Retry"
                                DownloadStatus.CLEANING_UP -> "Cleaning up…"
                                else -> "Pause"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    onClick = onCancel,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cancel_download_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.downloads_cancel_cd),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuedDownloadCard(
    item: DownloadEntity,
    onCancel: () -> Unit
) {
    SavePocketCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queued_download_card_${item.id}"),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MediaThumbnail(
                imageUrl = item.thumbnailUrl,
                contentDescription = item.title,
                isAudio = item.mediaCategory == MediaCategory.AUDIO,
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.downloads_waiting_prefix, item.formatLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("cancel_queued_button_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.downloads_cancel_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "filterPillBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "filterPillText"
    )

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor
        )
    }
}

@Composable
private fun SavedMediaCard(
    item: DownloadEntity,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit
) {
    SavePocketCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_item_card_${item.id}"),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MediaThumbnail(
                    imageUrl = item.thumbnailUrl,
                    contentDescription = item.title,
                    isAudio = item.mediaCategory == MediaCategory.AUDIO,
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.formatLabel} · ${item.sizeLabel}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onPlay,
                    shape = CircleShape,
                    color = LocalSavePocketColors.current.buttonContainer,
                    contentColor = LocalSavePocketColors.current.onButtonContainer,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("play_item_button_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.downloads_play),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    onClick = onOpenExternal,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("external_play_item_button_${item.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open ${item.title} in external player",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    onClick = onConvert,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("convert_item_button_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Transform,
                            contentDescription = stringResource(R.string.downloads_convert_cd, item.title),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.downloads_convert_ffmpeg),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_item_button_${item.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.downloads_delete_cd, item.title),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@AndroidOptIn(UnstableApi::class)
@Composable
private fun OfflineMediaPlayerSheet(
    item: DownloadEntity,
    downloadFolder: String,
    onDeleteMissingItem: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val storageExporter = remember(context) {
        (context.applicationContext as? SavePocketApplication)?.storageExporter
            ?: StorageExporter(context)
    }

    var retryToken by remember { mutableIntStateOf(0) }
    var isResolvingUri by remember(item.id, retryToken) { mutableStateOf(true) }
    var playableUri by remember(item.id, retryToken) { mutableStateOf<Uri?>(null) }
    var playerError by remember(item.id, retryToken) { mutableStateOf<String?>(null) }
    var externalActionError by remember(item.id, retryToken) { mutableStateOf<String?>(null) }

    var savedPositionMs by rememberSaveable(item.id) { mutableLongStateOf(0L) }
    var playbackSpeed by rememberSaveable(item.id) { mutableFloatStateOf(1f) }
    var isPlaying by remember(item.id) { mutableStateOf(false) }

    val resolvedMimeType = remember(item, storageExporter) {
        storageExporter.resolveMimeTypeForItem(item)
    }

    val fallbackDurationMs = remember(item.durationSeconds, item.duration) {
        if (item.durationSeconds > 0) {
            item.durationSeconds * 1000L
        } else {
            parseDurationSeconds(item.duration) * 1000L
        }
    }
    var durationMs by remember(item.id) { mutableLongStateOf(fallbackDurationMs) }
    var currentPositionMs by remember(item.id) { mutableLongStateOf(savedPositionMs) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(item.id, retryToken) {
        isResolvingUri = true
        playerError = null
        externalActionError = null
        val resolved = withContext(Dispatchers.IO) {
            storageExporter.createPlayableUri(context, item)
        }
        playableUri = resolved
        if (resolved == null) {
            playerError = "Media file is missing or could not be accessed."
        }
        isResolvingUri = false
    }

    val exoPlayer = remember(playableUri, retryToken) {
        playableUri?.let { uri ->
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .apply {
                    if (!resolvedMimeType.endsWith("/*")) {
                        setMimeType(resolvedMimeType)
                    }
                }
                .build()
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(mediaItem)
                if (savedPositionMs > 0L) {
                    seekTo(savedPositionMs)
                }
                setPlaybackSpeed(playbackSpeed)
                playWhenReady = true
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val playerDuration = exoPlayer.duration
                    if (playerDuration > 0L) {
                        durationMs = playerDuration
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        isPlaying = false
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isPlaying = false
                    playerError = error.localizedMessage ?: "Unable to play this media file."
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                savedPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        while (isActive) {
            if (!isSeeking) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                currentPositionMs = pos
                savedPositionMs = pos
                val dur = player.duration
                if (dur > 0L) {
                    durationMs = dur
                }
            }
            delay(250L)
        }
    }

    val resolvedFolder = item.savedFolderLabel.ifBlank { downloadFolder }
    val safeDurationMs = durationMs.coerceAtLeast(1_000L)
    val displayedPosMs = if (isSeeking) seekSliderMs else currentPositionMs.coerceIn(0L, safeDurationMs)
    val speedOptions = remember { listOf(1f, 1.25f, 1.5f, 2f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (item.mediaCategory == MediaCategory.AUDIO) {
                            Icons.Outlined.MusicNote
                        } else {
                            Icons.Outlined.Videocam
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = item.formatLabel,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("player_close_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            when {
                isResolvingUri -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                playerError != null || playableUri == null || exoPlayer == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = playerError ?: "Media file unavailable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { retryToken++ },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.testTag("player_retry_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            Surface(
                                onClick = onDeleteMissingItem,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("player_delete_missing_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Delete",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                item.mediaCategory == MediaCategory.VIDEO -> {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                                player = exoPlayer
                            }
                        },
                        update = { playerView ->
                            if (playerView.player !== exoPlayer) {
                                playerView.player = exoPlayer
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                        exoPlayer.seekTo(0L)
                                    }
                                    exoPlayer.play()
                                }
                            }
                            .testTag("player_video_surface")
                    )
                }

                else -> {
                    MediaThumbnail(
                        imageUrl = item.thumbnailUrl,
                        contentDescription = item.title,
                        isAudio = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val metaLine = listOfNotNull(
                item.channel.takeIf { it.isNotBlank() },
                resolvedFolder.takeIf { it.isNotBlank() },
                item.sizeLabel.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column {
            Slider(
                value = displayedPosMs.toFloat().coerceIn(0f, safeDurationMs.toFloat()),
                onValueChange = { nextMs ->
                    isSeeking = true
                    seekSliderMs = nextMs.toLong()
                },
                onValueChangeFinished = {
                    val target = seekSliderMs.coerceIn(0L, safeDurationMs)
                    exoPlayer?.seekTo(target)
                    currentPositionMs = target
                    savedPositionMs = target
                    isSeeking = false
                },
                valueRange = 0f..safeDurationMs.toFloat(),
                enabled = exoPlayer != null && playerError == null,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMillis(displayedPosMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (durationMs > 0L) formatMillis(durationMs) else item.duration,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val player = exoPlayer ?: return@IconButton
                    val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                    player.seekTo(target)
                    currentPositionMs = target
                    savedPositionMs = target
                },
                enabled = exoPlayer != null && playerError == null,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay10,
                    contentDescription = "Rewind 10 seconds",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Surface(
                onClick = {
                    val player = exoPlayer ?: return@Surface
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        if (player.playbackState == Player.STATE_ENDED) {
                            player.seekTo(0L)
                        }
                        player.play()
                    }
                },
                enabled = exoPlayer != null && playerError == null,
                shape = CircleShape,
                color = LocalSavePocketColors.current.buttonContainer,
                contentColor = LocalSavePocketColors.current.onButtonContainer,
                modifier = Modifier
                    .size(64.dp)
                    .testTag("player_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(20.dp))

            IconButton(
                onClick = {
                    val player = exoPlayer ?: return@IconButton
                    val target = (player.currentPosition + 10_000L).coerceAtMost(safeDurationMs)
                    player.seekTo(target)
                    currentPositionMs = target
                    savedPositionMs = target
                },
                enabled = exoPlayer != null && playerError == null,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Forward10,
                    contentDescription = "Forward 10 seconds",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Playback Speed Selector (1x, 1.25x, 1.5x, 2x)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            speedOptions.forEach { speed ->
                val selected = playbackSpeed == speed
                val label = when (speed) {
                    1f -> "1x"
                    1.25f -> "1.25x"
                    1.5f -> "1.5x"
                    else -> "2x"
                }
                Surface(
                    onClick = {
                        playbackSpeed = speed
                        exoPlayer?.setPlaybackSpeed(speed)
                    },
                    enabled = exoPlayer != null && playerError == null,
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("player_speed_${label}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Open With & Share Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    externalActionError = null
                    val result = storageExporter.openInExternalPlayer(context, item)
                    if (result.isFailure) {
                        externalActionError = result.exceptionOrNull()?.message
                            ?: "No compatible external player app installed."
                    }
                },
                enabled = playableUri != null,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("player_open_with_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open With",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Surface(
                onClick = {
                    externalActionError = null
                    val result = storageExporter.shareMediaFile(context, item)
                    if (result.isFailure) {
                        externalActionError = result.exceptionOrNull()?.message
                            ?: "Unable to share this media file."
                    }
                },
                enabled = playableUri != null,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("player_share_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (!externalActionError.isNullOrBlank()) {
            Text(
                text = externalActionError.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_external_error_text")
            )
        }
    }
}

private fun parseDurationSeconds(duration: String): Int {
    val parts = duration.split(":").mapNotNull { it.toIntOrNull() }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> 600
    }
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
