package com.example.data

enum class VideoContainer(val label: String, val flagValue: String?) {
    AUTO("Auto", null),
    MP4("MP4", "mp4"),
    MKV("MKV", "mkv"),
    WEBM("WEBM", "webm"),
    MOV("MOV", "mov")
}

enum class VideoCodec(val label: String, val sortValue: String?) {
    AUTO("Auto", null),
    H264("H.264", "vcodec:h264"),
    VP9("VP9", "vcodec:vp9"),
    AV1("AV1", "vcodec:av01"),
    HEVC("HEVC", "vcodec:h265")
}

enum class AudioFormat(val label: String, val flagValue: String) {
    BEST("Best", "best"),
    MP3("MP3", "mp3"),
    M4A("M4A", "m4a"),
    OPUS("OPUS", "opus"),
    FLAC("FLAC", "flac"),
    WAV("WAV", "wav"),
    AAC("AAC", "aac"),
    OGG("OGG", "vorbis")
}

enum class AudioBitrate(val label: String, val flagValue: String) {
    BEST("Best", "0"),
    K320("320 kbps", "320K"),
    K256("256 kbps", "256K"),
    K192("192 kbps", "192K"),
    K128("128 kbps", "128K"),
    K96("96 kbps", "96K")
}

enum class SubtitleLanguage(val label: String, val flagValue: String) {
    ENGLISH("English", "en"),
    AUTO("Auto", "en.*"),
    SPANISH("Spanish", "es"),
    HINDI("Hindi", "hi"),
    JAPANESE("Japanese", "ja"),
    ALL("All", "all")
}

enum class SubtitleFormat(val label: String, val flagValue: String) {
    BEST("Best", "best"),
    SRT("SRT", "srt"),
    VTT("VTT", "vtt"),
    ASS("ASS", "ass")
}

enum class SponsorBlockMode(val label: String) {
    OFF("Off"),
    REMOVE("Remove"),
    MARK("Mark chapters")
}

enum class SponsorBlockCategory(val label: String, val flagValue: String) {
    SPONSOR("Sponsors", "sponsor"),
    INTRO("Intro", "intro"),
    OUTRO("Outro", "outro"),
    SELF_PROMO("Self-Promo", "selfpromo"),
    INTERACTION("Interaction", "interaction"),
    FILLER("Filler", "filler"),
    PREVIEW("Preview", "preview"),
    MUSIC_OFFTOPIC("Music Off-Topic", "music_offtopic")
}

enum class FilenameTemplate(val label: String, val pattern: String) {
    TITLE("Title", "%(title)s.%(ext)s"),
    CHANNEL_TITLE("Channel - Title", "%(uploader)s - %(title)s.%(ext)s"),
    DATE_TITLE("Date - Title", "%(upload_date)s - %(title)s.%(ext)s"),
    PLAYLIST_INDEX("Index - Title", "%(playlist_index)02d - %(title)s.%(ext)s")
}

enum class SpeedLimit(val label: String, val flagValue: String?) {
    UNLIMITED("Unlimited", null),
    M1("1 MB/s", "1M"),
    M2("2 MB/s", "2M"),
    M5("5 MB/s", "5M"),
    M10("10 MB/s", "10M")
}

/**
 * Quote-aware shell-style flag tokenizer supporting single quotes, double quotes,
 * backslash escaping outside/inside double quotes, and whitespace separation.
 */
fun tokenizeCommandFlags(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val tokens = mutableListOf<String>()
    val current = StringBuilder()
    var inSingleQuote = false
    var inDoubleQuote = false
    var escaping = false
    var hasToken = false

    for (ch in raw) {
        when {
            escaping -> {
                current.append(ch)
                escaping = false
                hasToken = true
            }
            inSingleQuote -> {
                if (ch == '\'') {
                    inSingleQuote = false
                } else {
                    current.append(ch)
                }
            }
            inDoubleQuote -> {
                when (ch) {
                    '"' -> inDoubleQuote = false
                    '\\' -> escaping = true
                    else -> current.append(ch)
                }
            }
            else -> {
                when {
                    ch.isWhitespace() -> {
                        if (hasToken) {
                            tokens += current.toString()
                            current.clear()
                            hasToken = false
                        }
                    }
                    ch == '\'' -> {
                        inSingleQuote = true
                        hasToken = true
                    }
                    ch == '"' -> {
                        inDoubleQuote = true
                        hasToken = true
                    }
                    ch == '\\' -> {
                        escaping = true
                        hasToken = true
                    }
                    else -> {
                        current.append(ch)
                        hasToken = true
                    }
                }
            }
        }
    }

    if (escaping) {
        current.append('\\')
        hasToken = true
    }
    if (hasToken) {
        tokens += current.toString()
    }
    return tokens
}

internal fun quotePreviewToken(token: String): String {
    if (token.isEmpty()) return "\"\""
    val needsQuotes = token.any {
        it.isWhitespace() || it in charArrayOf('*', '[', ']', '(', ')', '%', '<', '>', ';', '&', '$', '"', '\'', '=')
    }
    return if (needsQuotes) {
        "\"${token.replace("\"", "\\\"")}\""
    } else {
        token
    }
}

data class YtDlpOptions(
    // 1. Video & Audio Formats
    val videoContainer: VideoContainer = VideoContainer.AUTO,
    val videoCodec: VideoCodec = VideoCodec.AUTO,
    val audioFormat: AudioFormat = AudioFormat.MP3,
    val audioBitrate: AudioBitrate = AudioBitrate.BEST,
    val remuxOnly: Boolean = true,
    // 2. Subtitles, Cover Art & Chapters
    val includeSubtitles: Boolean = true,
    val autoGeneratedSubs: Boolean = false,
    val embedSubtitles: Boolean = true,
    val subtitleLanguage: SubtitleLanguage = SubtitleLanguage.ENGLISH,
    val subtitleFormat: SubtitleFormat = SubtitleFormat.SRT,
    val saveCoverPicture: Boolean = false,
    val embedMetadata: Boolean = true,
    val embedChapters: Boolean = false,
    val splitChapters: Boolean = false,
    // 3. SponsorBlock
    val sponsorBlockMode: SponsorBlockMode = SponsorBlockMode.OFF,
    val sponsorBlockCategories: Set<SponsorBlockCategory> = DEFAULT_SPONSORBLOCK_CATEGORIES,
    // 4. Playlists & Naming
    val downloadPlaylist: Boolean = false,
    val filenameTemplate: FilenameTemplate = FilenameTemplate.TITLE,
    val restrictFilenames: Boolean = false,
    // 5. Performance, Network & Custom Flags
    val speedLimit: SpeedLimit = SpeedLimit.UNLIMITED,
    val concurrentFragments: Int = 4,
    val geoBypass: Boolean = true,
    val useBrowserCookies: Boolean = false,
    val customFlags: String = ""
) {
    fun activeCustomizationCount(clipEnabled: Boolean = false): Int {
        var count = 0
        if (videoContainer != VideoContainer.AUTO) count++
        if (videoCodec != VideoCodec.AUTO) count++
        if (audioFormat != AudioFormat.MP3) count++
        if (audioBitrate != AudioBitrate.BEST) count++
        if (!remuxOnly) count++
        if (!includeSubtitles) count++
        if (autoGeneratedSubs) count++
        if (!embedSubtitles) count++
        if (subtitleLanguage != SubtitleLanguage.ENGLISH) count++
        if (subtitleFormat != SubtitleFormat.SRT) count++
        if (saveCoverPicture) count++
        if (!embedMetadata) count++
        if (embedChapters) count++
        if (splitChapters) count++
        if (sponsorBlockMode != SponsorBlockMode.OFF) {
            count++
            if (sponsorBlockCategories != DEFAULT_SPONSORBLOCK_CATEGORIES) count++
        }
        if (clipEnabled) count++
        if (downloadPlaylist) count++
        if (filenameTemplate != FilenameTemplate.TITLE) count++
        if (restrictFilenames) count++
        if (speedLimit != SpeedLimit.UNLIMITED) count++
        if (concurrentFragments != 4) count++
        if (!geoBypass) count++
        if (useBrowserCookies) count++
        if (customFlags.isNotBlank()) count++
        return count
    }

    fun buildSummaryLabel(clipEnabled: Boolean = false): String {
        val parts = mutableListOf<String>()
        if (videoContainer != VideoContainer.AUTO) parts += videoContainer.label
        if (videoCodec != VideoCodec.AUTO) parts += videoCodec.label
        val audioSummary = if (audioBitrate != AudioBitrate.BEST) {
            "${audioFormat.label} ${audioBitrate.label.replace(" kbps", "k")}"
        } else {
            audioFormat.label
        }
        parts += audioSummary
        if (sponsorBlockMode != SponsorBlockMode.OFF) parts += "SponsorBlock"
        if (clipEnabled) parts += "Clip"
        if (downloadPlaylist) parts += "Playlist"
        if (speedLimit != SpeedLimit.UNLIMITED) parts += speedLimit.label
        return parts.take(4).joinToString(" · ")
    }

    fun buildDownloadFormatLabel(
        selectedFormat: DownloadFormat,
        clipEnabled: Boolean = false
    ): String {
        val base = if (selectedFormat.isAudio) {
            val bitrateSuffix = if (audioBitrate != AudioBitrate.BEST) {
                " ${audioBitrate.label.replace(" kbps", "k")}"
            } else {
                ""
            }
            "Audio ${audioFormat.label}$bitrateSuffix"
        } else {
            val containerSuffix = if (videoContainer != VideoContainer.AUTO) {
                " · ${videoContainer.label}"
            } else {
                ""
            }
            "${selectedFormat.shortLabel}$containerSuffix"
        }
        return if (clipEnabled) "$base · Clip" else base
    }

    /**
     * Builds the unquoted argument list (excluding the `yt-dlp` binary name) for execution.
     */
    fun buildYtDlpArgs(
        url: String,
        selectedFormat: DownloadFormat,
        clipEnabled: Boolean = false,
        clipStart: String = "00:00",
        clipEnd: String = "",
        playlistItemsRange: String = "",
        cookiesFilePath: String? = null,
        outputTemplateOverride: String? = null
    ): List<String> {
        val args = mutableListOf<String>()

        // Format selector
        if (selectedFormat.isAudio) {
            args += listOf("-x", "--audio-format", audioFormat.flagValue)
            args += listOf("--audio-quality", audioBitrate.flagValue)
        } else {
            val heightCap = when (selectedFormat) {
                DownloadFormat.ULTRA_4K -> 2160
                DownloadFormat.HD_1080P -> 1080
                DownloadFormat.DATA_SAVER_720P -> 720
                DownloadFormat.SMALL_480P -> 480
                DownloadFormat.AUDIO_MP3 -> 1080
            }
            args += listOf("-f", "bv*[height<=$heightCap]+ba/b[height<=$heightCap]")
            videoContainer.flagValue?.let { container ->
                if (remuxOnly) {
                    args += listOf("--merge-output-format", container)
                } else {
                    args += listOf("--recode-video", container)
                }
            }
            videoCodec.sortValue?.let { codec ->
                args += listOf("-S", codec)
            }
        }

        // Subtitles & Metadata
        if (includeSubtitles) {
            args += "--write-subs"
            if (autoGeneratedSubs) args += "--write-auto-subs"
            args += listOf("--sub-langs", subtitleLanguage.flagValue)
            args += listOf("--sub-format", subtitleFormat.flagValue)
            if (embedSubtitles && !selectedFormat.isAudio) args += "--embed-subs"
        }
        if (saveCoverPicture) args += "--embed-thumbnail"
        if (embedMetadata) args += "--embed-metadata"
        if (embedChapters) args += "--embed-chapters"
        if (splitChapters) args += "--split-chapters"

        // SponsorBlock
        if (sponsorBlockMode != SponsorBlockMode.OFF && sponsorBlockCategories.isNotEmpty()) {
            val cats = sponsorBlockCategories.joinToString(",") { it.flagValue }
            when (sponsorBlockMode) {
                SponsorBlockMode.REMOVE -> args += listOf("--sponsorblock-remove", cats)
                SponsorBlockMode.MARK -> args += listOf("--sponsorblock-mark", cats)
                SponsorBlockMode.OFF -> Unit
            }
        }

        // Clipping & Playlists
        if (clipEnabled) {
            val start = clipStart.trim().ifEmpty { "00:00" }
            val end = clipEnd.trim().ifEmpty { "inf" }
            args += listOf("--download-sections", "*$start-$end")
        }
        if (downloadPlaylist) {
            args += "--yes-playlist"
            if (playlistItemsRange.isNotBlank()) {
                args += listOf("-I", playlistItemsRange.trim())
            }
        } else {
            args += "--no-playlist"
        }

        // Naming
        val explicitOutput = outputTemplateOverride?.trim()?.takeIf { it.isNotEmpty() }
        if (explicitOutput != null) {
            args += listOf("-o", explicitOutput)
        } else if (filenameTemplate != FilenameTemplate.TITLE) {
            args += listOf("-o", filenameTemplate.pattern)
        }
        if (restrictFilenames) args += "--restrict-filenames"

        // Performance & Network
        speedLimit.flagValue?.let { rate ->
            args += listOf("-r", rate)
        }
        if (concurrentFragments != 1) {
            args += listOf("-N", concurrentFragments.toString())
        }
        if (geoBypass) args += "--geo-bypass"
        if (useBrowserCookies) {
            val cookiePath = cookiesFilePath?.trim()?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_COOKIES_PLACEHOLDER
            args += listOf("--cookies", cookiePath)
        }

        // Custom flags (quote-aware)
        if (customFlags.isNotBlank()) {
            args += tokenizeFlags(customFlags)
        }

        val targetUrl = url.trim().ifEmpty { "<VIDEO_URL>" }
        args += targetUrl
        return args
    }

    fun buildCommandPreview(
        url: String,
        selectedFormat: DownloadFormat,
        clipEnabled: Boolean,
        clipStart: String,
        clipEnd: String,
        playlistItemsRange: String,
        cookiesFilePath: String? = null
    ): String {
        val rawArgs = buildYtDlpArgs(
            url = url,
            selectedFormat = selectedFormat,
            clipEnabled = clipEnabled,
            clipStart = clipStart,
            clipEnd = clipEnd,
            playlistItemsRange = playlistItemsRange,
            cookiesFilePath = cookiesFilePath
        )
        val formatted = mutableListOf("yt-dlp")
        val lastIdx = rawArgs.lastIndex
        rawArgs.forEachIndexed { idx, arg ->
            formatted += if (idx == lastIdx) {
                "\"${arg.replace("\"", "\\\"")}\""
            } else {
                quotePreviewToken(arg)
            }
        }
        return formatted.joinToString(" ")
    }

    companion object {
        const val DEFAULT_COOKIES_PLACEHOLDER = "<internal_cookies.txt>"

        val DEFAULT_SPONSORBLOCK_CATEGORIES: Set<SponsorBlockCategory> = setOf(
            SponsorBlockCategory.SPONSOR,
            SponsorBlockCategory.INTRO,
            SponsorBlockCategory.OUTRO
        )

        fun tokenizeFlags(raw: String): List<String> = tokenizeCommandFlags(raw)
    }
}
