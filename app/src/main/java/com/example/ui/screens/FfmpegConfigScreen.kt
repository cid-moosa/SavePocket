package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadEntity
import com.example.data.FfmpegAudioBitrate
import com.example.data.FfmpegAudioCodec
import com.example.data.FfmpegContainer
import com.example.data.FfmpegEncodeSpeed
import com.example.data.FfmpegMode
import com.example.data.FfmpegOptions
import com.example.data.FfmpegPreset
import com.example.data.FfmpegQualityCrf
import com.example.data.FfmpegResolutionCap
import com.example.data.FfmpegVideoCodec
import com.example.ui.components.SavePocketCard
import com.example.ui.theme.LocalSavePocketColors
import com.example.ui.theme.MonoSmallStyle
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FfmpegConfigScreen(
    options: FfmpegOptions,
    targetItem: DownloadEntity?,
    initialShowAdvanced: Boolean,
    onUpdateOptions: ((FfmpegOptions) -> FfmpegOptions) -> Unit,
    onResetDefaults: () -> Unit,
    onApplyAndConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val effectiveOptions = remember(options) { options.coerced() }

    var showAdvancedSection by remember(initialShowAdvanced) {
        mutableStateOf(initialShowAdvanced || effectiveOptions.preset == FfmpegPreset.CUSTOM)
    }
    val clipboardManager = LocalClipboardManager.current
    var commandCopied by remember { mutableStateOf(false) }

    LaunchedEffect(commandCopied) {
        if (commandCopied) {
            delay(2_000L)
            commandCopied = false
        }
    }

    val inputName = remember(targetItem) {
        resolveTargetInputFilename(targetItem)
    }

    val commandPreview = remember(effectiveOptions, inputName) {
        effectiveOptions.buildFfmpegCommandPreview(
            inputFilename = inputName,
            outputBaseName = inputName.substringBeforeLast('.', inputName) + "_converted"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Sticky Top App Bar
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("ffmpeg_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.ffmpeg_back_cd),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ffmpeg_window_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.ffmpeg_window_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            TextButton(
                onClick = onResetDefaults,
                modifier = Modifier.testTag("ffmpeg_reset_button")
            ) {
                Text(
                    text = stringResource(R.string.ffmpeg_reset),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        // Scrollable Body: Simple Settings First, Advanced FFmpeg Settings Separated Below
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Optional Target Banner when converting an existing saved file from Downloads
            if (targetItem != null) {
                SavePocketCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = targetItem.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${targetItem.formatLabel} · ${targetItem.sizeLabel} → ${effectiveOptions.buildBadgeLabel()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Remux vs Transcode Terminology Explainer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TerminologyPillCard(
                    title = stringResource(R.string.ffmpeg_term_remux_title),
                    description = stringResource(R.string.ffmpeg_term_remux_desc),
                    icon = Icons.Outlined.Bolt,
                    highlighted = effectiveOptions.mode == FfmpegMode.REMUX && !effectiveOptions.outputContainer.isAudioOnly,
                    onClick = {
                        onUpdateOptions { current ->
                            if (current.outputContainer.isAudioOnly) {
                                current.applyingPreset(FfmpegPreset.FAST_REMUX)
                            } else {
                                current.copy(
                                    preset = if (current.outputContainer == FfmpegContainer.MP4) {
                                        FfmpegPreset.FAST_REMUX
                                    } else {
                                        FfmpegPreset.CUSTOM
                                    },
                                    mode = FfmpegMode.REMUX
                                ).coerced()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ffmpeg_term_remux_card")
                )
                TerminologyPillCard(
                    title = stringResource(R.string.ffmpeg_term_transcode_title),
                    description = stringResource(R.string.ffmpeg_term_transcode_desc),
                    icon = Icons.Outlined.Transform,
                    highlighted = effectiveOptions.mode == FfmpegMode.TRANSCODE,
                    onClick = {
                        onUpdateOptions { current ->
                            current.copy(
                                preset = if (current.preset == FfmpegPreset.FAST_REMUX) {
                                    FfmpegPreset.UNIVERSAL_MP4
                                } else {
                                    current.preset
                                },
                                mode = FfmpegMode.TRANSCODE
                            ).coerced()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ffmpeg_term_transcode_card")
                )
            }

            // SIMPLE SETTINGS SECTION
            Text(
                text = stringResource(R.string.ffmpeg_simple_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ffmpeg_presets_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.ffmpeg_presets_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val everydayPresets = listOf(
                    FfmpegPreset.UNIVERSAL_MP4,
                    FfmpegPreset.FAST_REMUX,
                    FfmpegPreset.APPLE_MOV,
                    FfmpegPreset.COMPACT_HEVC,
                    FfmpegPreset.AUDIO_ONLY
                )
                everydayPresets.forEach { preset ->
                    val selected = effectiveOptions.preset == preset
                    val presetIcon = when (preset) {
                        FfmpegPreset.FAST_REMUX -> Icons.Outlined.Bolt
                        FfmpegPreset.AUDIO_ONLY -> Icons.Outlined.MusicNote
                        FfmpegPreset.COMPACT_HEVC -> Icons.Outlined.HighQuality
                        else -> Icons.Outlined.Movie
                    }
                    PresetOptionCard(
                        title = preset.title,
                        subtitle = preset.subtitle,
                        icon = presetIcon,
                        selected = selected,
                        onClick = { onUpdateOptions { it.applyingPreset(preset) } },
                        testTagName = "ffmpeg_preset_${preset.name.lowercase()}"
                    )
                }
            }

            // Simple Output Container Selector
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
                    Text(
                        text = stringResource(R.string.ffmpeg_output_format),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FfmpegContainer.entries.forEach { container ->
                            FfmpegOptionChip(
                                label = container.label,
                                selected = effectiveOptions.outputContainer == container,
                                onClick = {
                                    onUpdateOptions { current ->
                                        current.copy(preset = FfmpegPreset.CUSTOM)
                                            .coerceForContainer(container)
                                    }
                                },
                                testTagName = "ffmpeg_container_${container.extension}"
                            )
                        }
                    }

                    Text(
                        text = effectiveOptions.buildSimpleSummary(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("ffmpeg_simple_summary_text")
                    )

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    val sourceExtLabel = remember(inputName) {
                        inputName.substringAfterLast('.', "source").uppercase(Locale.US)
                    }
                    val cleanupSubtitle = if (effectiveOptions.removeSourceAfterConvert) {
                        "Removes original $sourceExtLabel once FFmpeg finishes so only 1 file remains"
                    } else {
                        "Keeps both the original $sourceExtLabel and the converted ${effectiveOptions.outputContainer.label} file"
                    }

                    // No-Duplicate Auto-Cleanup Toggle
                    FfmpegSwitchRow(
                        title = stringResource(R.string.ffmpeg_remove_source),
                        subtitle = cleanupSubtitle,
                        checked = effectiveOptions.removeSourceAfterConvert,
                        onCheckedChange = { checked ->
                            onUpdateOptions { it.copy(removeSourceAfterConvert = checked) }
                        },
                        icon = Icons.Outlined.DeleteOutline,
                        testTagName = "ffmpeg_remove_source_switch"
                    )
                }
            }

            // ADVANCED FFMPEG SETTINGS SECTION (Collapsible / Toggleable inside the Window)
            val advChevronRotation by animateFloatAsState(
                targetValue = if (showAdvancedSection) 180f else 0f,
                label = "ffmpegAdvChevron"
            )

            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clickable { showAdvancedSection = !showAdvancedSection }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("ffmpeg_advanced_section_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (showAdvancedSection) {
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
                                tint = if (showAdvancedSection) {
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
                                text = stringResource(R.string.ffmpeg_advanced_toggle),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ffmpeg_advanced_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(advChevronRotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = showAdvancedSection,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            // Processing Technique: Remux vs Transcode
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.ffmpeg_mode_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FfmpegMode.entries.forEach { mode ->
                                        val modeEnabled = !(mode == FfmpegMode.REMUX && effectiveOptions.outputContainer.isAudioOnly)
                                        FfmpegOptionChip(
                                            label = mode.label,
                                            selected = effectiveOptions.mode == mode,
                                            enabled = modeEnabled,
                                            onClick = {
                                                onUpdateOptions { current ->
                                                    current.copy(
                                                        preset = FfmpegPreset.CUSTOM,
                                                        mode = mode
                                                    ).coerceForContainer(current.outputContainer)
                                                }
                                            },
                                            testTagName = "ffmpeg_mode_${mode.name.lowercase()}"
                                        )
                                    }
                                }
                                Text(
                                    text = effectiveOptions.mode.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Video Transcode Settings (hidden when audio-only container selected)
                            if (!effectiveOptions.outputContainer.isAudioOnly) {
                                val validVideoCodecs = remember(
                                    effectiveOptions.outputContainer,
                                    effectiveOptions.mode
                                ) {
                                    FfmpegOptions.validVideoCodecsFor(
                                        container = effectiveOptions.outputContainer,
                                        mode = effectiveOptions.mode
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.ffmpeg_video_codec),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        validVideoCodecs.forEach { codec ->
                                            FfmpegOptionChip(
                                                label = codec.label,
                                                selected = effectiveOptions.videoCodec == codec,
                                                onClick = {
                                                    onUpdateOptions { current ->
                                                        current.copy(
                                                            preset = FfmpegPreset.CUSTOM,
                                                            videoCodec = codec
                                                        ).coerced()
                                                    }
                                                },
                                                testTagName = "ffmpeg_vcodec_${codec.name.lowercase()}"
                                            )
                                        }
                                    }
                                }

                                if (effectiveOptions.mode == FfmpegMode.TRANSCODE &&
                                    effectiveOptions.videoCodec != FfmpegVideoCodec.COPY
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.ffmpeg_video_quality),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FfmpegQualityCrf.entries.forEach { crf ->
                                                FfmpegOptionChip(
                                                    label = "${crf.label} (${crf.crfValue})",
                                                    selected = effectiveOptions.qualityCrf == crf,
                                                    onClick = {
                                                        onUpdateOptions {
                                                            it.copy(
                                                                preset = FfmpegPreset.CUSTOM,
                                                                qualityCrf = crf
                                                            )
                                                        }
                                                    },
                                                    testTagName = "ffmpeg_crf_${crf.name.lowercase()}"
                                                )
                                            }
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.ffmpeg_encode_speed),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FfmpegEncodeSpeed.entries.forEach { speed ->
                                                FfmpegOptionChip(
                                                    label = speed.label,
                                                    selected = effectiveOptions.encodeSpeed == speed,
                                                    onClick = {
                                                        onUpdateOptions {
                                                            it.copy(
                                                                preset = FfmpegPreset.CUSTOM,
                                                                encodeSpeed = speed
                                                            )
                                                        }
                                                    },
                                                    testTagName = "ffmpeg_speed_${speed.flagValue}"
                                                )
                                            }
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.ffmpeg_resolution_cap),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FfmpegResolutionCap.entries.forEach { cap ->
                                                FfmpegOptionChip(
                                                    label = cap.label,
                                                    selected = effectiveOptions.resolutionCap == cap,
                                                    onClick = {
                                                        onUpdateOptions {
                                                            it.copy(
                                                                preset = FfmpegPreset.CUSTOM,
                                                                resolutionCap = cap
                                                            )
                                                        }
                                                    },
                                                    testTagName = "ffmpeg_res_${cap.name.lowercase()}"
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            // Audio Codec & Bitrate
                            val validAudioCodecs = remember(
                                effectiveOptions.outputContainer,
                                effectiveOptions.mode
                            ) {
                                FfmpegOptions.validAudioCodecsFor(
                                    container = effectiveOptions.outputContainer,
                                    mode = effectiveOptions.mode
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.ffmpeg_audio_codec),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    validAudioCodecs.forEach { codec ->
                                        FfmpegOptionChip(
                                            label = codec.label,
                                            selected = effectiveOptions.audioCodec == codec,
                                            onClick = {
                                                onUpdateOptions { current ->
                                                    current.copy(
                                                        preset = FfmpegPreset.CUSTOM,
                                                        audioCodec = codec
                                                    ).coerced()
                                                }
                                            },
                                            testTagName = "ffmpeg_acodec_${codec.name.lowercase()}"
                                        )
                                    }
                                }
                            }

                            if (effectiveOptions.mode == FfmpegMode.TRANSCODE &&
                                effectiveOptions.audioCodec != FfmpegAudioCodec.COPY &&
                                effectiveOptions.audioCodec != FfmpegAudioCodec.FLAC
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.ffmpeg_audio_bitrate),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FfmpegAudioBitrate.entries.forEach { bitrate ->
                                            FfmpegOptionChip(
                                                label = bitrate.label,
                                                selected = effectiveOptions.audioBitrate == bitrate,
                                                onClick = {
                                                    onUpdateOptions {
                                                        it.copy(
                                                            preset = FfmpegPreset.CUSTOM,
                                                            audioBitrate = bitrate
                                                        )
                                                    }
                                                },
                                                testTagName = "ffmpeg_abitrate_${bitrate.flagValue}"
                                            )
                                        }
                                    }
                                }

                                FfmpegSwitchRow(
                                    title = stringResource(R.string.ffmpeg_downmix_stereo),
                                    subtitle = stringResource(R.string.ffmpeg_downmix_stereo_desc),
                                    checked = effectiveOptions.downmixStereo,
                                    onCheckedChange = { checked ->
                                        onUpdateOptions {
                                            it.copy(preset = FfmpegPreset.CUSTOM, downmixStereo = checked)
                                        }
                                    },
                                    icon = Icons.Outlined.SwapHoriz,
                                    testTagName = "ffmpeg_downmix_switch"
                                )
                            }

                            if (effectiveOptions.outputContainer == FfmpegContainer.MP4 ||
                                effectiveOptions.outputContainer == FfmpegContainer.MOV
                            ) {
                                FfmpegSwitchRow(
                                    title = stringResource(R.string.ffmpeg_faststart_mp4),
                                    subtitle = stringResource(R.string.ffmpeg_faststart_mp4_desc),
                                    checked = effectiveOptions.fastStartMp4,
                                    onCheckedChange = { checked ->
                                        onUpdateOptions {
                                            it.copy(preset = FfmpegPreset.CUSTOM, fastStartMp4 = checked)
                                        }
                                    },
                                    icon = Icons.Outlined.Bolt,
                                    testTagName = "ffmpeg_faststart_switch"
                                )
                            }

                            // Custom Flags Input
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.ffmpeg_custom_flags),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    if (options.customFlags.isEmpty()) {
                                        Text(
                                            text = "e.g. -threads 4 -map_metadata 0",
                                            style = MonoSmallStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = options.customFlags,
                                        onValueChange = { flags ->
                                            onUpdateOptions {
                                                it.copy(preset = FfmpegPreset.CUSTOM, customFlags = flags)
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = MonoSmallStyle.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ffmpeg_custom_flags_input")
                                    )
                                }
                            }

                            // Live FFmpeg Command Preview (Ready for Antigravity Backend Handoff)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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
                                                imageVector = Icons.Outlined.Terminal,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.ffmpeg_command_preview),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Surface(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(commandPreview))
                                                commandCopied = true
                                            },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 40.dp)
                                                .testTag("ffmpeg_copy_command_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (commandCopied) {
                                                        Icons.Outlined.Check
                                                    } else {
                                                        Icons.Outlined.ContentCopy
                                                    },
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

                                    Text(
                                        text = commandPreview,
                                        style = MonoSmallStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("ffmpeg_command_preview_text")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Action Bar
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val extColors = LocalSavePocketColors.current
            Button(
                onClick = onApplyAndConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extColors.buttonContainer,
                    contentColor = extColors.onButtonContainer
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("ffmpeg_apply_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Transform,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (targetItem != null) {
                        stringResource(R.string.ffmpeg_apply_existing)
                    } else {
                        stringResource(R.string.ffmpeg_apply_new)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun TerminologyPillCard(
    title: String,
    description: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            LocalSavePocketColors.current.cardContainer
        },
        label = "termCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "termCardBorder"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, borderColor),
        modifier = modifier.defaultMinSize(minHeight = 96.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun PresetOptionCard(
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
        label = "presetBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "presetBorder"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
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
private fun FfmpegOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    enabled: Boolean = true
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "ffmpegChipBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "ffmpegChipText"
    )

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.42f)
            .background(bgColor)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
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

private fun resolveTargetInputFilename(targetItem: DownloadEntity?): String {
    if (targetItem == null) return "downloaded_source.mkv"

    val localPath = targetItem.localFilePath?.trim().orEmpty()
    if (localPath.isNotEmpty()) {
        val name = File(localPath).name.trim()
        val ext = name.substringAfterLast('.', "")
        if (name.isNotEmpty() && ext.isNotEmpty() && ext != name) {
            return name
        }
    }

    val uriSegment = targetItem.outputUri
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { raw -> runCatching { Uri.parse(raw).lastPathSegment }.getOrNull() }
        ?.substringAfterLast('/')
        ?.trim()
        .orEmpty()
    if (uriSegment.isNotEmpty()) {
        val ext = uriSegment.substringAfterLast('.', "")
        if (ext.isNotEmpty() && ext != uriSegment && ext.length in 2..5) {
            return uriSegment
        }
    }

    val slug = targetItem.title.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifEmpty { "video" }

    val ext = resolveExtensionFromMetadata(targetItem)
    return "$slug.$ext"
}

private fun resolveExtensionFromMetadata(item: DownloadEntity): String {
    val mime = item.mimeType.trim().lowercase(Locale.US)
    when {
        mime.contains("mp4") && mime.startsWith("video") -> return "mp4"
        mime.contains("quicktime") || mime.endsWith("/mov") -> return "mov"
        mime.contains("webm") -> return "webm"
        mime.contains("matroska") || mime.contains("mkv") -> return "mkv"
        mime == "audio/mpeg" || mime.contains("mp3") -> return "mp3"
        mime.contains("m4a") || mime.contains("aac") || (mime.startsWith("audio") && mime.contains("mp4")) -> return "m4a"
        mime.contains("opus") || mime.contains("ogg") -> return "opus"
        mime.contains("flac") -> return "flac"
        mime.contains("wav") -> return "wav"
    }

    val knownExtensions = listOf("mp4", "mov", "webm", "mkv", "m4a", "mp3", "opus", "flac", "wav")
    val formatLower = item.formatLabel.lowercase(Locale.US)
    knownExtensions.firstOrNull { ext ->
        Regex("""\b$ext\b""").containsMatchIn(formatLower)
    }?.let { return it }

    val containerLower = item.targetContainer.trim().lowercase(Locale.US)
    if (containerLower in knownExtensions) {
        return containerLower
    }

    return "mkv"
}

@Composable
private fun FfmpegSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
}
