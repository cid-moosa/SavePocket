package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Sd
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined._4k
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioBitrate
import com.example.data.DownloadFormat
import com.example.data.FfmpegOptions
import com.example.data.FfmpegPreset
import com.example.data.LinkNotice
import com.example.data.PreviewErrorReason
import com.example.data.PreviewUiState
import com.example.data.UrlValidationState
import com.example.data.UserPreferences
import com.example.data.VideoContainer
import com.example.data.YtDlpOptions
import com.example.ui.HomeUiState
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.SavePocketCard
import com.example.ui.components.YtDlpAdvancedOptionsSheet
import com.example.ui.theme.LocalSavePocketColors

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    preferences: UserPreferences,
    bottomContentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
    onUrlChanged: (String) -> Unit,
    onClearUrl: () -> Unit,
    onPasteLink: (String?) -> Unit,
    onRetryPreviewFetch: () -> Unit,
    onSelectFormat: (DownloadFormat) -> Unit,
    onToggleMoreQualities: () -> Unit,
    onToggleFfmpegEnabled: (Boolean) -> Unit,
    onUpdateFfmpegOptions: ((FfmpegOptions) -> FfmpegOptions) -> Unit,
    onOpenFfmpegWindow: (Boolean) -> Unit,
    onOpenAdvancedSheet: () -> Unit,
    onCloseAdvancedSheet: () -> Unit,
    onUpdateYtDlpOptions: ((YtDlpOptions) -> YtDlpOptions) -> Unit,
    onResetYtDlpOptions: () -> Unit,
    onToggleClipEnabled: (Boolean) -> Unit,
    onClipStartChanged: (String) -> Unit,
    onClipEndChanged: (String) -> Unit,
    onPlaylistItemsRangeChanged: (String) -> Unit,
    onDownloadNow: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onOpenInAppAuth: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var isInputFocused by remember { mutableStateOf(false) }
    val ytDlp = preferences.ytDlp
    val ffmpeg = preferences.ffmpeg

    val containerSuffix = if (ytDlp.videoContainer != VideoContainer.AUTO) {
        " · ${ytDlp.videoContainer.label}"
    } else {
        ""
    }
    val audioTitleLabel = if (ytDlp.audioBitrate != AudioBitrate.BEST) {
        "${ytDlp.audioFormat.label} · ${ytDlp.audioBitrate.label.replace(" kbps", "k")}"
    } else {
        ytDlp.audioFormat.label
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .nestedScroll(nestedScrollConnection)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 24.dp, bottom = bottomContentPadding.calculateBottomPadding() + 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section 1: URL Input + Quick Clear + Paste Link
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.home_url_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val inputBorderColor by animateColorAsState(
                    targetValue = when {
                        isInputFocused -> MaterialTheme.colorScheme.primary
                        homeState.urlValidation is UrlValidationState.Invalid -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    label = "urlInputBorder"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(LocalSavePocketColors.current.cardContainer)
                        .border(1.dp, inputBorderColor, RoundedCornerShape(28.dp))
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (homeState.urlInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.home_url_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = homeState.urlInput,
                            onValueChange = onUrlChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isInputFocused = it.isFocused }
                                .testTag("video_url_input")
                        )
                    }

                    if (homeState.urlInput.isNotEmpty()) {
                        IconButton(
                            onClick = onClearUrl,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("clear_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.home_clear_link_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val clipText = clipboardManager.getText()?.text
                            onPasteLink(clipText)
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("paste_link_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_paste_link),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                UrlValidationIndicator(validation = homeState.urlValidation)

                AnimatedVisibility(
                    visible = homeState.linkNotice != LinkNotice.NONE,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val noticeText = when (homeState.linkNotice) {
                        LinkNotice.CLIPBOARD_AUTO_PASTED -> stringResource(R.string.home_clipboard_detected)
                        LinkNotice.SHARED_FROM_APP -> stringResource(R.string.home_shared_detected)
                        LinkNotice.CLIPBOARD_EMPTY -> stringResource(R.string.home_clipboard_empty)
                        LinkNotice.NONE -> ""
                    }
                    val noticeColor = if (homeState.linkNotice == LinkNotice.CLIPBOARD_EMPTY) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        LocalSavePocketColors.current.success
                    }
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = noticeColor,
                        modifier = Modifier
                            .padding(start = 12.dp, top = 2.dp)
                            .testTag("link_notice_label")
                    )
                }
            }

            // Section 2: Conditional Verification Preview Card (HIDDEN silently on empty or random text)
            AnimatedVisibility(
                visible = homeState.previewState !is PreviewUiState.Idle,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                when (val previewState = homeState.previewState) {
                    PreviewUiState.Idle -> Unit

                    PreviewUiState.Loading -> {
                        SavePocketCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_preview_loading"),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.home_preview_loading),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    is PreviewUiState.Success -> {
                        val preview = previewState.preview
                        SavePocketCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_preview_card"),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                ) {
                                    MediaThumbnail(
                                        imageUrl = preview.thumbnailUrl,
                                        contentDescription = preview.title,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (preview.platform.isNotBlank() || preview.isPlaylist) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (preview.platform.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                ) {
                                                    Text(
                                                        text = preview.platform,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            if (preview.isPlaylist) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ) {
                                                    val playlistLabel = if (preview.playlistCount != null && preview.playlistCount > 0) {
                                                        "Playlist · ${preview.playlistCount}"
                                                    } else {
                                                        "Playlist"
                                                    }
                                                    Text(
                                                        text = playlistLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (preview.duration.isNotBlank()) {
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ) {
                                            Text(
                                                text = preview.duration,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = preview.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val channelLine = buildList {
                                        if (preview.channel.isNotBlank()) add(preview.channel)
                                        if (preview.isPlaylist && preview.playlistCount != null && preview.playlistCount > 0) {
                                            add("${preview.playlistCount} videos")
                                        }
                                    }.joinToString(" · ")
                                    if (channelLine.isNotBlank()) {
                                        Text(
                                            text = channelLine,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is PreviewUiState.Error -> {
                        val errorTitle = when (previewState.reason) {
                            PreviewErrorReason.INVALID_URL -> stringResource(R.string.home_preview_error_invalid_title)
                            PreviewErrorReason.OFFLINE -> stringResource(R.string.home_preview_error_offline_title)
                            PreviewErrorReason.AUTH_REQUIRED -> stringResource(R.string.home_preview_error_auth_title)
                            PreviewErrorReason.UNAVAILABLE -> stringResource(R.string.home_preview_error_unavailable_title)
                        }
                        val errorDesc = previewState.message?.takeIf { it.isNotBlank() } ?: when (previewState.reason) {
                            PreviewErrorReason.INVALID_URL -> stringResource(R.string.home_preview_error_invalid_desc)
                            PreviewErrorReason.OFFLINE -> stringResource(R.string.home_preview_error_offline_desc)
                            PreviewErrorReason.AUTH_REQUIRED -> stringResource(R.string.home_preview_error_auth_desc)
                            PreviewErrorReason.UNAVAILABLE -> stringResource(R.string.home_preview_error_unavailable_desc)
                        }

                        SavePocketCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_preview_error_card"),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.errorContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (previewState.reason == PreviewErrorReason.AUTH_REQUIRED) {
                                                Icons.Outlined.LockOpen
                                            } else {
                                                Icons.Outlined.ErrorOutline
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = errorTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = errorDesc,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (previewState.reason == PreviewErrorReason.AUTH_REQUIRED) {
                                        Surface(
                                            onClick = onOpenInAppAuth,
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("preview_sign_in_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LockOpen,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Sign in to unlock",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        onClick = onRetryPreviewFetch,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("preview_retry_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.home_preview_retry),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Format Picker + More Qualities + Full yt-dlp Advanced Options Trigger
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.home_choose_format),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Top 3 everyday choices upfront
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormatOptionCard(
                        title = "${stringResource(R.string.format_hd_title)}$containerSuffix",
                        subtitle = stringResource(R.string.format_hd_desc),
                        icon = Icons.Outlined.Hd,
                        selected = homeState.selectedFormat == DownloadFormat.HD_1080P,
                        onClick = { onSelectFormat(DownloadFormat.HD_1080P) },
                        testTagName = "format_card_hd"
                    )
                    FormatOptionCard(
                        title = "${stringResource(R.string.format_saver_title)}$containerSuffix",
                        subtitle = stringResource(R.string.format_saver_desc),
                        icon = Icons.Outlined.Sd,
                        selected = homeState.selectedFormat == DownloadFormat.DATA_SAVER_720P,
                        onClick = { onSelectFormat(DownloadFormat.DATA_SAVER_720P) },
                        testTagName = "format_card_saver"
                    )
                    FormatOptionCard(
                        title = stringResource(R.string.format_audio_title, audioTitleLabel),
                        subtitle = stringResource(R.string.format_audio_desc),
                        icon = Icons.Outlined.MusicNote,
                        selected = homeState.selectedFormat == DownloadFormat.AUDIO_MP3,
                        onClick = { onSelectFormat(DownloadFormat.AUDIO_MP3) },
                        testTagName = "format_card_audio"
                    )
                }

                // Collapsible More Qualities (4K & 480p)
                val extraFormatSelected = !homeState.selectedFormat.isPrimaryChoice
                val moreChevronRotation by animateFloatAsState(
                    targetValue = if (homeState.moreQualitiesExpanded) 180f else 0f,
                    label = "moreQualitiesChevron"
                )

                SavePocketCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(onClick = onToggleMoreQualities)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("more_qualities_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (extraFormatSelected) {
                                    stringResource(
                                        R.string.home_more_qualities_selected,
                                        homeState.selectedFormat.shortLabel
                                    )
                                } else {
                                    stringResource(R.string.home_more_qualities)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (extraFormatSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(moreChevronRotation)
                            )
                        }

                        AnimatedVisibility(
                            visible = homeState.moreQualitiesExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FormatOptionCard(
                                        title = "${stringResource(R.string.format_4k_title)}$containerSuffix",
                                        subtitle = stringResource(R.string.format_4k_desc),
                                        icon = Icons.Outlined._4k,
                                        selected = homeState.selectedFormat == DownloadFormat.ULTRA_4K,
                                        onClick = { onSelectFormat(DownloadFormat.ULTRA_4K) },
                                        testTagName = "format_card_4k"
                                    )
                                    FormatOptionCard(
                                        title = "${stringResource(R.string.format_small_title)}$containerSuffix",
                                        subtitle = stringResource(R.string.format_small_desc),
                                        icon = Icons.Outlined.Smartphone,
                                        selected = homeState.selectedFormat == DownloadFormat.SMALL_480P,
                                        onClick = { onSelectFormat(DownloadFormat.SMALL_480P) },
                                        testTagName = "format_card_small"
                                    )
                                }
                            }
                        }
                    }
                }

                // Simple FFmpeg Compatibility Card (Inline Simple Presets + Forward to Separate Window)
                HomeFfmpegCompatibilityCard(
                    ffmpeg = ffmpeg,
                    onToggleEnabled = onToggleFfmpegEnabled,
                    onSelectQuickPreset = { preset ->
                        onUpdateFfmpegOptions { it.applyingPreset(preset).copy(enabled = true) }
                    },
                    onOpenFfmpegWindow = onOpenFfmpegWindow
                )

                // Full yt-dlp Advanced Options Sheet Trigger Card
                val customCount = ytDlp.activeCustomizationCount(homeState.clipEnabled)
                val summaryLabel = if (customCount > 0) {
                    ytDlp.buildSummaryLabel(homeState.clipEnabled)
                } else {
                    stringResource(R.string.home_advanced_default_summary)
                }

                SavePocketCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable(onClick = onOpenAdvancedSheet)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("advanced_options_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (customCount > 0) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = if (customCount > 0) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_advanced_options),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (customCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text(
                                                text = "$customCount",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = summaryLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Section 4: Primary Download Button & Saving Toast Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val canStartDownload = (homeState.urlValidation is UrlValidationState.Valid ||
                    homeState.previewState is PreviewUiState.Success) &&
                    !homeState.isStartingDownload
                val extColors = LocalSavePocketColors.current
                Button(
                    onClick = onDownloadNow,
                    enabled = canStartDownload,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extColors.buttonContainer,
                        contentColor = extColors.onButtonContainer,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("download_now_button")
                ) {
                    if (homeState.isStartingDownload) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Starting…",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = if (ffmpeg.enabled) Icons.Outlined.Transform else Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (ffmpeg.enabled) {
                                stringResource(R.string.home_download_and_convert)
                            } else {
                                stringResource(R.string.home_download_now)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AnimatedVisibility(
                    visible = homeState.showSavingBanner,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val extendedColors = LocalSavePocketColors.current
                    Surface(
                        onClick = onOpenDownloadsTab,
                        shape = RoundedCornerShape(16.dp),
                        color = extendedColors.successContainer,
                        contentColor = extendedColors.onSuccessContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saving_toast_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (homeState.savingBannerUsesFfmpeg) {
                                        stringResource(R.string.home_saving_convert_banner)
                                    } else {
                                        stringResource(R.string.home_saving_banner)
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.home_view_downloads),
                                style = MaterialTheme.typography.labelMedium,
                                color = extendedColors.onSuccessContainer
                            )
                        }
                    }
                }
            }
        }
    }

    if (homeState.isAdvancedSheetOpen) {
        YtDlpAdvancedOptionsSheet(
            urlInput = homeState.urlInput,
            selectedFormat = homeState.selectedFormat,
            options = ytDlp,
            clipEnabled = homeState.clipEnabled,
            clipStart = homeState.clipStart,
            clipEnd = homeState.clipEnd,
            playlistItemsRange = homeState.playlistItemsRange,
            onUpdateOptions = onUpdateYtDlpOptions,
            onToggleClipEnabled = onToggleClipEnabled,
            onClipStartChanged = onClipStartChanged,
            onClipEndChanged = onClipEndChanged,
            onPlaylistItemsRangeChanged = onPlaylistItemsRangeChanged,
            onResetDefaults = onResetYtDlpOptions,
            onDismiss = onCloseAdvancedSheet,
            onOpenInAppAuth = onOpenInAppAuth
        )
    }
}

@Composable
private fun UrlValidationIndicator(validation: UrlValidationState) {
    val extendedColors = LocalSavePocketColors.current
    when (validation) {
        UrlValidationState.Empty -> {
            Row(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .testTag("url_validation_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Supports YouTube, Vimeo, TikTok, Instagram, SoundCloud & direct media links",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        is UrlValidationState.Valid -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_validation_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = extendedColors.successContainer,
                    contentColor = extendedColors.onSuccessContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Valid link · ${validation.platformLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (validation.isPlaylist) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Text(
                            text = "Playlist",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        is UrlValidationState.Invalid -> {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.testTag("url_validation_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Invalid URL · ${validation.reason}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            LocalSavePocketColors.current.cardContainer
        },
        label = "formatCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "formatCardBorder"
    )
    val iconBoxBg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "formatIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "formatIconTint"
    )
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBoxBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HomeFfmpegCompatibilityCard(
    ffmpeg: FfmpegOptions,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectQuickPreset: (FfmpegPreset) -> Unit,
    onOpenFfmpegWindow: (Boolean) -> Unit
) {
    val quickPresets = remember {
        listOf(
            FfmpegPreset.UNIVERSAL_MP4 to "MP4 · H.264",
            FfmpegPreset.FAST_REMUX to "MP4 · Remux",
            FfmpegPreset.APPLE_MOV to "MOV · H.264",
            FfmpegPreset.COMPACT_HEVC to "MP4 · HEVC",
            FfmpegPreset.AUDIO_ONLY to "Audio M4A"
        )
    }

    SavePocketCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable { onToggleEnabled(!ffmpeg.enabled) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("home_ffmpeg_card_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (ffmpeg.enabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Transform,
                        contentDescription = null,
                        tint = if (ffmpeg.enabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_ffmpeg_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (ffmpeg.enabled) {
                            ffmpeg.buildSimpleSummary()
                        } else {
                            stringResource(R.string.home_ffmpeg_off_desc)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (ffmpeg.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = ffmpeg.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    modifier = Modifier.testTag("home_ffmpeg_switch")
                )
            }

            AnimatedVisibility(
                visible = ffmpeg.enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPresets.forEach { (preset, shortTitle) ->
                            val selected = ffmpeg.preset == preset
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                label = "homeFfmpegChipBg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                label = "homeFfmpegChipFg"
                            )
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .clickable(role = Role.RadioButton) {
                                        onSelectQuickPreset(preset)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("home_ffmpeg_quick_${preset.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = shortTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = fg
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onOpenFfmpegWindow(false) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("home_open_ffmpeg_window_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.home_ffmpeg_configure),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { onOpenFfmpegWindow(true) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("home_open_ffmpeg_advanced_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Advanced FFmpeg",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

