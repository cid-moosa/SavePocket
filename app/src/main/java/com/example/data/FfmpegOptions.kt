package com.example.data

enum class FfmpegPreset(
    val title: String,
    val subtitle: String,
    val mode: FfmpegMode,
    val container: FfmpegContainer,
    val videoCodec: FfmpegVideoCodec,
    val audioCodec: FfmpegAudioCodec,
    val qualityCrf: FfmpegQualityCrf,
    val encodeSpeed: FfmpegEncodeSpeed,
    val fastStartMp4: Boolean
) {
    UNIVERSAL_MP4(
        title = "Universal Phone & TV",
        subtitle = "MP4 · H.264 + AAC · Works everywhere",
        mode = FfmpegMode.TRANSCODE,
        container = FfmpegContainer.MP4,
        videoCodec = FfmpegVideoCodec.H264,
        audioCodec = FfmpegAudioCodec.AAC,
        qualityCrf = FfmpegQualityCrf.BALANCED,
        encodeSpeed = FfmpegEncodeSpeed.FAST,
        fastStartMp4 = true
    ),
    FAST_REMUX(
        title = "Fast Remux (Lossless)",
        subtitle = "MP4 · Copy streams · Seconds, zero quality loss",
        mode = FfmpegMode.REMUX,
        container = FfmpegContainer.MP4,
        videoCodec = FfmpegVideoCodec.COPY,
        audioCodec = FfmpegAudioCodec.COPY,
        qualityCrf = FfmpegQualityCrf.BALANCED,
        encodeSpeed = FfmpegEncodeSpeed.FAST,
        fastStartMp4 = true
    ),
    APPLE_MOV(
        title = "Apple & Video Editors",
        subtitle = "MOV · H.264 + AAC · Smooth scrubbing",
        mode = FfmpegMode.TRANSCODE,
        container = FfmpegContainer.MOV,
        videoCodec = FfmpegVideoCodec.H264,
        audioCodec = FfmpegAudioCodec.AAC,
        qualityCrf = FfmpegQualityCrf.HIGH,
        encodeSpeed = FfmpegEncodeSpeed.MEDIUM,
        fastStartMp4 = true
    ),
    COMPACT_HEVC(
        title = "Compact Size (HEVC)",
        subtitle = "MP4 · H.265 + AAC · Smaller storage footprint",
        mode = FfmpegMode.TRANSCODE,
        container = FfmpegContainer.MP4,
        videoCodec = FfmpegVideoCodec.H265,
        audioCodec = FfmpegAudioCodec.AAC,
        qualityCrf = FfmpegQualityCrf.BALANCED,
        encodeSpeed = FfmpegEncodeSpeed.FAST,
        fastStartMp4 = true
    ),
    AUDIO_ONLY(
        title = "Extract Audio Only",
        subtitle = "M4A · AAC 192k · High compatibility audio",
        mode = FfmpegMode.TRANSCODE,
        container = FfmpegContainer.M4A,
        videoCodec = FfmpegVideoCodec.COPY,
        audioCodec = FfmpegAudioCodec.AAC,
        qualityCrf = FfmpegQualityCrf.BALANCED,
        encodeSpeed = FfmpegEncodeSpeed.FAST,
        fastStartMp4 = false
    ),
    CUSTOM(
        title = "Custom FFmpeg",
        subtitle = "Manual codec, CRF & custom flags",
        mode = FfmpegMode.TRANSCODE,
        container = FfmpegContainer.MP4,
        videoCodec = FfmpegVideoCodec.H264,
        audioCodec = FfmpegAudioCodec.AAC,
        qualityCrf = FfmpegQualityCrf.BALANCED,
        encodeSpeed = FfmpegEncodeSpeed.FAST,
        fastStartMp4 = true
    )
}

enum class FfmpegMode(val label: String, val summary: String) {
    REMUX(
        label = "Remux (Fast Copy)",
        summary = "Re-wraps streams into a compatible container (-c copy) with zero re-encoding"
    ),
    TRANSCODE(
        label = "Transcode (Re-encode)",
        summary = "Converts video & audio codecs for older TVs, phones, and editors"
    )
}

enum class FfmpegContainer(
    val label: String,
    val extension: String,
    val isAudioOnly: Boolean = false
) {
    MP4("MP4", "mp4"),
    MOV("MOV", "mov"),
    MKV("MKV", "mkv"),
    WEBM("WEBM", "webm"),
    M4A("M4A", "m4a", isAudioOnly = true),
    MP3("MP3", "mp3", isAudioOnly = true)
}

enum class FfmpegVideoCodec(
    val label: String,
    val ffmpegEncoder: String,
    val hint: String
) {
    COPY("Stream Copy", "copy", "Instant lossless remux"),
    H264("H.264 (AVC)", "libx264", "Universal playback"),
    H265("H.265 (HEVC)", "libx265", "Smaller high-res files"),
    VP9("VP9", "libvpx-vp9", "WebM standard"),
    AV1("AV1", "libaom-av1", "Modern high efficiency")
}

enum class FfmpegQualityCrf(val label: String, val crfValue: Int, val hint: String) {
    HIGH("High Quality", 18, "CRF 18 · Sharpest"),
    BALANCED("Balanced", 23, "CRF 23 · Recommended"),
    COMPACT("Compact", 28, "CRF 28 · Smallest")
}

enum class FfmpegEncodeSpeed(val label: String, val flagValue: String) {
    ULTRAFAST("Ultrafast", "ultrafast"),
    FAST("Fast", "fast"),
    MEDIUM("Medium", "medium"),
    SLOW("Slow", "slow")
}

enum class FfmpegResolutionCap(val label: String, val maxHeight: Int?) {
    ORIGINAL("Original", null),
    P1080("1080p", 1080),
    P720("720p", 720),
    P480("480p", 480)
}

enum class FfmpegAudioCodec(val label: String, val ffmpegEncoder: String) {
    COPY("Copy Stream", "copy"),
    AAC("AAC", "aac"),
    MP3("MP3", "libmp3lame"),
    OPUS("Opus", "libopus"),
    FLAC("FLAC", "flac")
}

enum class FfmpegAudioBitrate(val label: String, val flagValue: String) {
    K128("128 kbps", "128k"),
    K192("192 kbps", "192k"),
    K256("256 kbps", "256k"),
    K320("320 kbps", "320k")
}

data class FfmpegOptions(
    val enabled: Boolean = false,
    val preset: FfmpegPreset = FfmpegPreset.UNIVERSAL_MP4,
    val mode: FfmpegMode = FfmpegMode.TRANSCODE,
    val outputContainer: FfmpegContainer = FfmpegContainer.MP4,
    val videoCodec: FfmpegVideoCodec = FfmpegVideoCodec.H264,
    val qualityCrf: FfmpegQualityCrf = FfmpegQualityCrf.BALANCED,
    val encodeSpeed: FfmpegEncodeSpeed = FfmpegEncodeSpeed.FAST,
    val resolutionCap: FfmpegResolutionCap = FfmpegResolutionCap.ORIGINAL,
    val audioCodec: FfmpegAudioCodec = FfmpegAudioCodec.AAC,
    val audioBitrate: FfmpegAudioBitrate = FfmpegAudioBitrate.K192,
    val downmixStereo: Boolean = true,
    val fastStartMp4: Boolean = true,
    val removeSourceAfterConvert: Boolean = true,
    val customFlags: String = ""
) {
    fun applyingPreset(selectedPreset: FfmpegPreset): FfmpegOptions {
        if (selectedPreset == FfmpegPreset.CUSTOM) {
            return copy(preset = FfmpegPreset.CUSTOM).coerced()
        }
        return copy(
            preset = selectedPreset,
            mode = selectedPreset.mode,
            outputContainer = selectedPreset.container,
            videoCodec = selectedPreset.videoCodec,
            audioCodec = selectedPreset.audioCodec,
            qualityCrf = selectedPreset.qualityCrf,
            encodeSpeed = selectedPreset.encodeSpeed,
            fastStartMp4 = selectedPreset.fastStartMp4
        ).coerced()
    }

    /**
     * Returns a copy of these options with mode/codecs coerced to be valid for [container].
     */
    fun coerceForContainer(container: FfmpegContainer = outputContainer): FfmpegOptions {
        if (container.isAudioOnly) {
            val validAudio = validAudioCodecsFor(container, FfmpegMode.TRANSCODE)
            val nextAudio = if (audioCodec in validAudio) audioCodec else validAudio.first()
            return copy(
                outputContainer = container,
                mode = FfmpegMode.TRANSCODE,
                videoCodec = FfmpegVideoCodec.COPY,
                audioCodec = nextAudio,
                fastStartMp4 = false
            )
        }

        val nextFastStart = if (container == FfmpegContainer.MP4 || container == FfmpegContainer.MOV) {
            fastStartMp4
        } else {
            false
        }

        if (mode == FfmpegMode.REMUX) {
            return copy(
                outputContainer = container,
                videoCodec = FfmpegVideoCodec.COPY,
                audioCodec = FfmpegAudioCodec.COPY,
                fastStartMp4 = nextFastStart
            )
        }

        val validVideo = validVideoCodecsFor(container, FfmpegMode.TRANSCODE)
        val validAudio = validAudioCodecsFor(container, FfmpegMode.TRANSCODE)
        return copy(
            outputContainer = container,
            videoCodec = if (videoCodec in validVideo) videoCodec else validVideo.first(),
            audioCodec = if (audioCodec in validAudio) audioCodec else validAudio.first(),
            fastStartMp4 = nextFastStart
        )
    }

    fun coerced(): FfmpegOptions = coerceForContainer(outputContainer)

    fun buildBadgeLabel(): String {
        val effective = coerced()
        return when {
            effective.outputContainer.isAudioOnly ->
                "${effective.outputContainer.label} · ${effective.audioCodec.label}"
            effective.mode == FfmpegMode.REMUX ->
                "${effective.outputContainer.label} · Remux"
            else ->
                "${effective.outputContainer.label} · ${effective.videoCodec.label} + ${effective.audioCodec.label}"
        }
    }

    fun buildSimpleSummary(): String {
        val effective = coerced()
        val cleanupSuffix = if (effective.removeSourceAfterConvert) {
            " · Auto-remove original"
        } else {
            " · Keep both"
        }
        return when {
            effective.outputContainer.isAudioOnly ->
                "${effective.outputContainer.label} Audio (${effective.audioCodec.label})$cleanupSuffix"
            effective.mode == FfmpegMode.REMUX ->
                "Fast Remux to ${effective.outputContainer.label} (Lossless)$cleanupSuffix"
            else ->
                "${effective.outputContainer.label} · ${effective.videoCodec.label} + ${effective.audioCodec.label}$cleanupSuffix"
        }
    }

    fun buildEstimatedSizeLabel(baseSizeLabel: String): String {
        val effective = coerced()
        val baseMb = MediaCatalog.parseSizeMb(baseSizeLabel)
        if (baseMb <= 0.0) return baseSizeLabel
        val multiplier = when {
            effective.outputContainer.isAudioOnly -> 0.14
            effective.mode == FfmpegMode.REMUX -> 1.0
            effective.videoCodec == FfmpegVideoCodec.H265 || effective.videoCodec == FfmpegVideoCodec.AV1 -> 0.72
            effective.qualityCrf == FfmpegQualityCrf.HIGH -> 1.15
            effective.qualityCrf == FfmpegQualityCrf.COMPACT -> 0.68
            else -> 0.92
        }
        val adjustedMb = (baseMb * multiplier).coerceAtLeast(4.0)
        return MediaCatalog.formatStorageMb(adjustedMb)
    }

    /**
     * Builds the unquoted FFmpeg argument list (excluding the `ffmpeg` binary name) for execution.
     */
    fun buildFfmpegArgs(
        inputPath: String,
        outputPath: String
    ): List<String> {
        val effective = coerced()
        val args = mutableListOf("-y", "-i", inputPath)
        val isRemux = effective.mode == FfmpegMode.REMUX && !effective.outputContainer.isAudioOnly

        if (effective.outputContainer.isAudioOnly) {
            args += "-vn"
        } else if (isRemux) {
            args += listOf("-c:v", "copy")
        } else {
            args += listOf("-c:v", effective.videoCodec.ffmpegEncoder)
            args += listOf("-crf", effective.qualityCrf.crfValue.toString())
            if (effective.videoCodec == FfmpegVideoCodec.VP9 || effective.videoCodec == FfmpegVideoCodec.AV1) {
                args += listOf("-b:v", "0", "-row-mt", "1")
            }
            if (effective.videoCodec == FfmpegVideoCodec.H264 || effective.videoCodec == FfmpegVideoCodec.H265) {
                args += listOf("-preset", effective.encodeSpeed.flagValue)
            }
            effective.resolutionCap.maxHeight?.let { maxH ->
                args += listOf("-vf", "scale=-2:'min($maxH,ih)'")
            }
            if (effective.videoCodec == FfmpegVideoCodec.H264) {
                args += listOf("-pix_fmt", "yuv420p")
            }
        }

        if (isRemux) {
            args += listOf("-c:a", "copy")
        } else {
            args += listOf("-c:a", effective.audioCodec.ffmpegEncoder)
            if (effective.audioCodec != FfmpegAudioCodec.FLAC) {
                args += listOf("-b:a", effective.audioBitrate.flagValue)
            }
            if (effective.downmixStereo) {
                args += listOf("-ac", "2")
            }
        }

        if (effective.fastStartMp4 && (effective.outputContainer == FfmpegContainer.MP4 || effective.outputContainer == FfmpegContainer.MOV)) {
            args += listOf("-movflags", "+faststart")
        }

        if (effective.customFlags.isNotBlank()) {
            args += tokenizeCommandFlags(effective.customFlags)
        }

        args += outputPath
        return args
    }

    fun buildFfmpegCommandPreview(
        inputFilename: String = "source_download.mkv",
        outputBaseName: String = "final_output"
    ): String {
        val effective = coerced()
        val safeInput = inputFilename.trim().ifEmpty { "source_download.mkv" }
        val safeOutputBase = outputBaseName.trim().ifEmpty { "final_output" }
        val outFile = "$safeOutputBase.${effective.outputContainer.extension}"
        val rawArgs = buildFfmpegArgs(inputPath = safeInput, outputPath = outFile)

        val formatted = mutableListOf("ffmpeg")
        rawArgs.forEachIndexed { idx, arg ->
            // Quote inputPath (index 2) and outputPath (last) explicitly for clarity
            formatted += if (idx == 2 || idx == rawArgs.lastIndex) {
                "\"${arg.replace("\"", "\\\"")}\""
            } else {
                quotePreviewToken(arg)
            }
        }

        return if (effective.removeSourceAfterConvert) {
            "${formatted.joinToString(" ")} && rm -f \"${safeInput.replace("\"", "\\\"")}\""
        } else {
            formatted.joinToString(" ")
        }
    }

    companion object {
        fun validVideoCodecsFor(
            container: FfmpegContainer,
            mode: FfmpegMode = FfmpegMode.TRANSCODE
        ): List<FfmpegVideoCodec> {
            if (container.isAudioOnly) return emptyList()
            if (mode == FfmpegMode.REMUX) return listOf(FfmpegVideoCodec.COPY)
            return when (container) {
                FfmpegContainer.MP4 -> listOf(
                    FfmpegVideoCodec.H264,
                    FfmpegVideoCodec.H265,
                    FfmpegVideoCodec.VP9,
                    FfmpegVideoCodec.AV1
                )
                FfmpegContainer.MOV -> listOf(
                    FfmpegVideoCodec.H264,
                    FfmpegVideoCodec.H265
                )
                FfmpegContainer.MKV -> listOf(
                    FfmpegVideoCodec.H264,
                    FfmpegVideoCodec.H265,
                    FfmpegVideoCodec.VP9,
                    FfmpegVideoCodec.AV1
                )
                FfmpegContainer.WEBM -> listOf(
                    FfmpegVideoCodec.VP9,
                    FfmpegVideoCodec.AV1
                )
                FfmpegContainer.M4A, FfmpegContainer.MP3 -> emptyList()
            }
        }

        fun validAudioCodecsFor(
            container: FfmpegContainer,
            mode: FfmpegMode = FfmpegMode.TRANSCODE
        ): List<FfmpegAudioCodec> {
            if (!container.isAudioOnly && mode == FfmpegMode.REMUX) {
                return listOf(FfmpegAudioCodec.COPY)
            }
            return when (container) {
                FfmpegContainer.MP4 -> listOf(
                    FfmpegAudioCodec.AAC,
                    FfmpegAudioCodec.MP3,
                    FfmpegAudioCodec.OPUS
                )
                FfmpegContainer.MOV -> listOf(
                    FfmpegAudioCodec.AAC,
                    FfmpegAudioCodec.MP3
                )
                FfmpegContainer.MKV -> listOf(
                    FfmpegAudioCodec.AAC,
                    FfmpegAudioCodec.OPUS,
                    FfmpegAudioCodec.FLAC,
                    FfmpegAudioCodec.MP3
                )
                FfmpegContainer.WEBM -> listOf(
                    FfmpegAudioCodec.OPUS
                )
                FfmpegContainer.M4A -> listOf(
                    FfmpegAudioCodec.AAC
                )
                FfmpegContainer.MP3 -> listOf(
                    FfmpegAudioCodec.MP3
                )
            }
        }
    }
}
