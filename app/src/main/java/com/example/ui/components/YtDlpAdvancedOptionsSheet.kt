package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioBitrate
import com.example.data.AudioFormat
import com.example.data.DownloadFormat
import com.example.data.FilenameTemplate
import com.example.data.SpeedLimit
import com.example.data.SponsorBlockCategory
import com.example.data.SponsorBlockMode
import com.example.data.SubtitleFormat
import com.example.data.SubtitleLanguage
import com.example.data.VideoCodec
import com.example.data.VideoContainer
import com.example.data.YtDlpOptions
import com.example.ui.theme.LocalSavePocketColors
import com.example.ui.theme.MonoSmallStyle
import kotlinx.coroutines.delay

private enum class YtDlpSectionFilter(val label: String) {
    ALL("All"),
    FORMATS("Formats"),
    SUBTITLES("Subtitles"),
    SPONSORBLOCK("SponsorBlock"),
    CLIPS("Clips & Files"),
    NETWORK("Network")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YtDlpAdvancedOptionsSheet(
    urlInput: String,
    selectedFormat: DownloadFormat,
    options: YtDlpOptions,
    clipEnabled: Boolean,
    clipStart: String,
    clipEnd: String,
    playlistItemsRange: String,
    onUpdateOptions: ((YtDlpOptions) -> YtDlpOptions) -> Unit,
    onToggleClipEnabled: (Boolean) -> Unit,
    onClipStartChanged: (String) -> Unit,
    onClipEndChanged: (String) -> Unit,
    onPlaylistItemsRangeChanged: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
    cookiesFilePath: String? = null,
    onOpenInAppAuth: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeFilter by remember { mutableStateOf(YtDlpSectionFilter.ALL) }
    val clipboardManager = LocalClipboardManager.current
    var commandCopied by remember { mutableStateOf(false) }

    LaunchedEffect(commandCopied) {
        if (commandCopied) {
            delay(2_000L)
            commandCopied = false
        }
    }

    val generatedCommand = remember(
        urlInput,
        selectedFormat,
        options,
        clipEnabled,
        clipStart,
        clipEnd,
        playlistItemsRange,
        cookiesFilePath
    ) {
        options.buildCommandPreview(
            url = urlInput,
            selectedFormat = selectedFormat,
            clipEnabled = clipEnabled,
            clipStart = clipStart,
            clipEnd = clipEnd,
            playlistItemsRange = playlistItemsRange,
            cookiesFilePath = cookiesFilePath
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Sticky Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_advanced_options),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ytdlp_sheet_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier.testTag("ytdlp_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.ytdlp_reset),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = LocalSavePocketColors.current.buttonContainer,
                        contentColor = LocalSavePocketColors.current.onButtonContainer,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("ytdlp_done_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.ytdlp_done),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YtDlpSectionFilter.entries.forEach { section ->
                    OptionChip(
                        label = section.label,
                        selected = activeFilter == section,
                        onClick = { activeFilter = section },
                        testTagName = "ytdlp_tab_${section.name.lowercase()}"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Smooth Scrollable yt-dlp Option Groups
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Video & Audio Formats
                if (activeFilter == YtDlpSectionFilter.ALL || activeFilter == YtDlpSectionFilter.FORMATS) {
                    YtDlpCategoryCard(
                        icon = Icons.Outlined.Movie,
                        title = stringResource(R.string.ytdlp_cat_formats),
                        flagHint = "--merge-output-format · --audio-format"
                    ) {
                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_video_container),
                            subtitle = stringResource(R.string.ytdlp_video_container_desc)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoContainer.entries.forEach { container ->
                                OptionChip(
                                    label = container.label,
                                    selected = options.videoContainer == container,
                                    onClick = { onUpdateOptions { it.copy(videoContainer = container) } },
                                    testTagName = "ytdlp_container_${container.name.lowercase()}"
                                )
                            }
                        }

                        SectionDivider()

                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_video_codec),
                            subtitle = stringResource(R.string.ytdlp_video_codec_desc)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoCodec.entries.forEach { codec ->
                                OptionChip(
                                    label = codec.label,
                                    selected = options.videoCodec == codec,
                                    onClick = { onUpdateOptions { it.copy(videoCodec = codec) } },
                                    testTagName = "ytdlp_codec_${codec.name.lowercase()}"
                                )
                            }
                        }

                        SectionDivider()

                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_audio_format),
                            subtitle = stringResource(R.string.ytdlp_audio_format_desc)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudioFormat.entries.forEach { audio ->
                                OptionChip(
                                    label = audio.label,
                                    selected = options.audioFormat == audio,
                                    onClick = { onUpdateOptions { it.copy(audioFormat = audio) } },
                                    testTagName = "ytdlp_audio_${audio.name.lowercase()}"
                                )
                            }
                        }

                        SectionDivider()

                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_audio_bitrate),
                            subtitle = stringResource(R.string.ytdlp_audio_bitrate_desc)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudioBitrate.entries.forEach { bitrate ->
                                OptionChip(
                                    label = bitrate.label,
                                    selected = options.audioBitrate == bitrate,
                                    onClick = { onUpdateOptions { it.copy(audioBitrate = bitrate) } },
                                    testTagName = "ytdlp_bitrate_${bitrate.name.lowercase()}"
                                )
                            }
                        }

                        SectionDivider()

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_remux_only),
                            subtitle = stringResource(R.string.ytdlp_remux_only_desc),
                            checked = options.remuxOnly,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(remuxOnly = checked) } },
                            testTagName = "ytdlp_switch_remux"
                        )
                    }
                }

                // 2. Subtitles, Cover Art & Chapters
                if (activeFilter == YtDlpSectionFilter.ALL || activeFilter == YtDlpSectionFilter.SUBTITLES) {
                    YtDlpCategoryCard(
                        icon = Icons.Outlined.Subtitles,
                        title = stringResource(R.string.ytdlp_cat_subtitles),
                        flagHint = "--write-subs · --embed-thumbnail · --embed-chapters"
                    ) {
                        SheetSwitchRow(
                            title = stringResource(R.string.home_include_subtitles),
                            subtitle = stringResource(R.string.home_include_subtitles_desc),
                            checked = options.includeSubtitles,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(includeSubtitles = checked) } },
                            testTagName = "switch_include_subtitles"
                        )

                        AnimatedVisibility(
                            visible = options.includeSubtitles,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SheetSwitchRow(
                                    title = stringResource(R.string.ytdlp_auto_subs),
                                    subtitle = stringResource(R.string.ytdlp_auto_subs_desc),
                                    checked = options.autoGeneratedSubs,
                                    onCheckedChange = { checked ->
                                        onUpdateOptions { it.copy(autoGeneratedSubs = checked) }
                                    },
                                    testTagName = "ytdlp_switch_auto_subs"
                                )

                                SheetSwitchRow(
                                    title = stringResource(R.string.ytdlp_embed_subs),
                                    subtitle = stringResource(R.string.ytdlp_embed_subs_desc),
                                    checked = options.embedSubtitles,
                                    onCheckedChange = { checked ->
                                        onUpdateOptions { it.copy(embedSubtitles = checked) }
                                    },
                                    testTagName = "ytdlp_switch_embed_subs"
                                )

                                OptionGroupLabel(
                                    title = stringResource(R.string.ytdlp_sub_language),
                                    subtitle = null
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SubtitleLanguage.entries.forEach { lang ->
                                        OptionChip(
                                            label = lang.label,
                                            selected = options.subtitleLanguage == lang,
                                            onClick = { onUpdateOptions { it.copy(subtitleLanguage = lang) } },
                                            testTagName = "ytdlp_sub_lang_${lang.name.lowercase()}"
                                        )
                                    }
                                }

                                OptionGroupLabel(
                                    title = stringResource(R.string.ytdlp_sub_format),
                                    subtitle = null
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SubtitleFormat.entries.forEach { fmt ->
                                        OptionChip(
                                            label = fmt.label,
                                            selected = options.subtitleFormat == fmt,
                                            onClick = { onUpdateOptions { it.copy(subtitleFormat = fmt) } },
                                            testTagName = "ytdlp_sub_fmt_${fmt.name.lowercase()}"
                                        )
                                    }
                                }
                            }
                        }

                        SectionDivider()

                        SheetSwitchRow(
                            title = stringResource(R.string.home_save_cover),
                            subtitle = stringResource(R.string.home_save_cover_desc),
                            checked = options.saveCoverPicture,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(saveCoverPicture = checked) } },
                            testTagName = "switch_save_cover"
                        )

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_embed_metadata),
                            subtitle = stringResource(R.string.ytdlp_embed_metadata_desc),
                            checked = options.embedMetadata,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(embedMetadata = checked) } },
                            testTagName = "ytdlp_switch_metadata"
                        )

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_embed_chapters),
                            subtitle = stringResource(R.string.ytdlp_embed_chapters_desc),
                            checked = options.embedChapters,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(embedChapters = checked) } },
                            testTagName = "ytdlp_switch_chapters"
                        )

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_split_chapters),
                            subtitle = stringResource(R.string.ytdlp_split_chapters_desc),
                            checked = options.splitChapters,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(splitChapters = checked) } },
                            testTagName = "ytdlp_switch_split_chapters"
                        )
                    }
                }

                // 3. SponsorBlock
                if (activeFilter == YtDlpSectionFilter.ALL || activeFilter == YtDlpSectionFilter.SPONSORBLOCK) {
                    YtDlpCategoryCard(
                        icon = Icons.Outlined.FastForward,
                        title = stringResource(R.string.ytdlp_cat_sponsorblock),
                        flagHint = "--sponsorblock-remove · --sponsorblock-mark"
                    ) {
                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_sponsorblock_mode),
                            subtitle = stringResource(R.string.ytdlp_sponsorblock_desc)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SponsorBlockMode.entries.forEach { mode ->
                                OptionChip(
                                    label = mode.label,
                                    selected = options.sponsorBlockMode == mode,
                                    onClick = { onUpdateOptions { it.copy(sponsorBlockMode = mode) } },
                                    modifier = Modifier.weight(1f),
                                    testTagName = "ytdlp_sb_mode_${mode.name.lowercase()}"
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = options.sponsorBlockMode != SponsorBlockMode.OFF,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionDivider()
                                OptionGroupLabel(
                                    title = stringResource(R.string.ytdlp_sponsorblock_segments),
                                    subtitle = null
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SponsorBlockCategory.entries.forEach { category ->
                                        val isSelected = category in options.sponsorBlockCategories
                                        OptionChip(
                                            label = category.label,
                                            selected = isSelected,
                                            onClick = {
                                                onUpdateOptions { current ->
                                                    val next = if (isSelected) {
                                                        current.sponsorBlockCategories - category
                                                    } else {
                                                        current.sponsorBlockCategories + category
                                                    }
                                                    current.copy(sponsorBlockCategories = next)
                                                }
                                            },
                                            testTagName = "ytdlp_sb_cat_${category.name.lowercase()}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Clipping, Playlists & File Naming
                if (activeFilter == YtDlpSectionFilter.ALL || activeFilter == YtDlpSectionFilter.CLIPS) {
                    YtDlpCategoryCard(
                        icon = Icons.Outlined.ContentCut,
                        title = stringResource(R.string.ytdlp_cat_clips),
                        flagHint = "--download-sections · --yes-playlist · -o"
                    ) {
                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_clip_range),
                            subtitle = stringResource(R.string.ytdlp_clip_range_desc),
                            checked = clipEnabled,
                            onCheckedChange = onToggleClipEnabled,
                            testTagName = "ytdlp_switch_clip"
                        )

                        AnimatedVisibility(
                            visible = clipEnabled,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CompactMonoInput(
                                    label = stringResource(R.string.ytdlp_clip_start),
                                    value = clipStart,
                                    placeholder = "00:00",
                                    onValueChange = onClipStartChanged,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ytdlp_clip_start_input")
                                )
                                CompactMonoInput(
                                    label = stringResource(R.string.ytdlp_clip_end),
                                    value = clipEnd,
                                    placeholder = "02:30",
                                    onValueChange = onClipEndChanged,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ytdlp_clip_end_input")
                                )
                            }
                        }

                        SectionDivider()

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_playlist_mode),
                            subtitle = stringResource(R.string.ytdlp_playlist_mode_desc),
                            checked = options.downloadPlaylist,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(downloadPlaylist = checked) } },
                            testTagName = "ytdlp_switch_playlist"
                        )

                        AnimatedVisibility(
                            visible = options.downloadPlaylist,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            CompactMonoInput(
                                label = stringResource(R.string.ytdlp_playlist_items),
                                value = playlistItemsRange,
                                placeholder = "1-5, 8",
                                onValueChange = onPlaylistItemsRangeChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ytdlp_playlist_items_input")
                            )
                        }

                        SectionDivider()

                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_filename_style),
                            subtitle = options.filenameTemplate.pattern
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilenameTemplate.entries.forEach { template ->
                                OptionChip(
                                    label = template.label,
                                    selected = options.filenameTemplate == template,
                                    onClick = { onUpdateOptions { it.copy(filenameTemplate = template) } },
                                    testTagName = "ytdlp_template_${template.name.lowercase()}"
                                )
                            }
                        }

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_restrict_filenames),
                            subtitle = stringResource(R.string.ytdlp_restrict_filenames_desc),
                            checked = options.restrictFilenames,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(restrictFilenames = checked) } },
                            testTagName = "ytdlp_switch_restrict_filenames"
                        )
                    }
                }

                // 5. Performance, Network & Custom Flags
                if (activeFilter == YtDlpSectionFilter.ALL || activeFilter == YtDlpSectionFilter.NETWORK) {
                    YtDlpCategoryCard(
                        icon = Icons.Outlined.Speed,
                        title = stringResource(R.string.ytdlp_cat_network),
                        flagHint = "-r · -N · --geo-bypass · --cookies"
                    ) {
                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_speed_limit),
                            subtitle = stringResource(R.string.ytdlp_speed_limit_desc)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpeedLimit.entries.forEach { limit ->
                                OptionChip(
                                    label = limit.label,
                                    selected = options.speedLimit == limit,
                                    onClick = { onUpdateOptions { it.copy(speedLimit = limit) } },
                                    testTagName = "ytdlp_speed_${limit.name.lowercase()}"
                                )
                            }
                        }

                        SectionDivider()

                        OptionGroupLabel(
                            title = stringResource(R.string.ytdlp_concurrent_fragments),
                            subtitle = stringResource(R.string.ytdlp_concurrent_fragments_desc)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 2, 4, 8).forEach { count ->
                                OptionChip(
                                    label = "${count}x",
                                    selected = options.concurrentFragments == count,
                                    onClick = { onUpdateOptions { it.copy(concurrentFragments = count) } },
                                    modifier = Modifier.weight(1f),
                                    testTagName = "ytdlp_fragments_$count"
                                )
                            }
                        }

                        SectionDivider()

                        SheetSwitchRow(
                            title = stringResource(R.string.ytdlp_geo_bypass),
                            subtitle = stringResource(R.string.ytdlp_geo_bypass_desc),
                            checked = options.geoBypass,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(geoBypass = checked) } },
                            testTagName = "ytdlp_switch_geo_bypass"
                        )

                        SheetSwitchRow(
                            title = "Use In-App Session Cookies",
                            subtitle = "Automatically sync cookies from SavePocket's built-in sign-in browser for age-restricted or protected videos",
                            checked = options.useBrowserCookies,
                            onCheckedChange = { checked -> onUpdateOptions { it.copy(useBrowserCookies = checked) } },
                            testTagName = "ytdlp_switch_cookies"
                        )

                        AnimatedVisibility(
                            visible = options.useBrowserCookies && onOpenInAppAuth != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                onClick = { onOpenInAppAuth?.invoke() },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("ytdlp_open_in_app_auth")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Sign in with In-App Browser",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        SectionDivider()

                        CompactMonoInput(
                            label = stringResource(R.string.ytdlp_custom_flags),
                            value = options.customFlags,
                            placeholder = "--write-description --no-mtime",
                            onValueChange = { flags -> onUpdateOptions { it.copy(customFlags = flags) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ytdlp_custom_flags_input")
                        )
                    }
                }

                // Live Generated yt-dlp Command Preview Card
                SavePocketCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ytdlp_command_preview),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Surface(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(generatedCommand))
                                    commandCopied = true
                                },
                                shape = CircleShape,
                                color = if (commandCopied) {
                                    LocalSavePocketColors.current.successContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (commandCopied) {
                                    LocalSavePocketColors.current.onSuccessContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.testTag("ytdlp_copy_command_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (commandCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (commandCopied) {
                                            stringResource(R.string.ytdlp_copied)
                                        } else {
                                            stringResource(R.string.ytdlp_copy)
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = generatedCommand,
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .testTag("ytdlp_command_text")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun YtDlpCategoryCard(
    icon: ImageVector,
    title: String,
    flagHint: String,
    content: @Composable () -> Unit
) {
    SavePocketCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = flagHint,
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun OptionGroupLabel(title: String, subtitle: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = ""
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "ytdlpChipBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "ytdlpChipText"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "ytdlpChipBorder"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SavePocketSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = title,
            modifier = Modifier.testTag(testTagName)
        )
    }
}

@Composable
private fun CompactMonoInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MonoSmallStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    )
}
