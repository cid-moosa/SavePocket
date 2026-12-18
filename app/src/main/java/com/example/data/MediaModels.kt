package com.example.data

import java.util.Locale

enum class DownloadFormat(
    val id: String,
    val shortLabel: String,
    val sizeLabel: String,
    val isAudio: Boolean,
    val isPrimaryChoice: Boolean
) {
    ULTRA_4K(
        id = "4k",
        shortLabel = "4K Ultra HD",
        sizeLabel = "480 MB",
        isAudio = false,
        isPrimaryChoice = false
    ),
    HD_1080P(
        id = "hd",
        shortLabel = "HD Video",
        sizeLabel = "142 MB",
        isAudio = false,
        isPrimaryChoice = true
    ),
    DATA_SAVER_720P(
        id = "saver",
        shortLabel = "Data Saver",
        sizeLabel = "68 MB",
        isAudio = false,
        isPrimaryChoice = true
    ),
    SMALL_480P(
        id = "small",
        shortLabel = "Small Video",
        sizeLabel = "34 MB",
        isAudio = false,
        isPrimaryChoice = false
    ),
    AUDIO_MP3(
        id = "audio",
        shortLabel = "Audio MP3",
        sizeLabel = "12 MB",
        isAudio = true,
        isPrimaryChoice = true
    )
}

enum class DownloadStatus {
    DOWNLOADING,
    REMUXING,
    TRANSCODING,
    CLEANING_UP,
    PAUSED,
    WAITING_FOR_WIFI,
    FAILED,
    QUEUED,
    SAVED;

    val isProcessingActive: Boolean
        get() = this == DOWNLOADING ||
            this == REMUXING ||
            this == TRANSCODING ||
            this == CLEANING_UP

    val isActiveSlotItem: Boolean
        get() = isProcessingActive ||
            this == PAUSED ||
            this == WAITING_FOR_WIFI ||
            this == FAILED
}

enum class MediaCategory {
    VIDEO,
    AUDIO
}

enum class DownloadsFilter {
    ALL,
    VIDEO,
    AUDIO
}

enum class LinkNotice {
    NONE,
    CLIPBOARD_AUTO_PASTED,
    SHARED_FROM_APP,
    CLIPBOARD_EMPTY
}

sealed interface UrlValidationState {
    data object Empty : UrlValidationState
    data class Valid(
        val normalizedUrl: String,
        val platformLabel: String,
        val isPlaylist: Boolean = false
    ) : UrlValidationState

    data class Invalid(val reason: String) : UrlValidationState
}

enum class PreviewErrorReason {
    INVALID_URL,
    OFFLINE,
    AUTH_REQUIRED,
    UNAVAILABLE
}

data class MediaPreview(
    val url: String,
    val title: String,
    val channel: String,
    val duration: String,
    val thumbnailUrl: String,
    val durationSeconds: Int = 0,
    val platform: String = "",
    val isPlaylist: Boolean = false,
    val playlistCount: Int? = null,
    val estimatedSizesByFormat: Map<DownloadFormat, String> = emptyMap()
)

sealed interface PreviewUiState {
    data object Idle : PreviewUiState
    data object Loading : PreviewUiState
    data class Success(val preview: MediaPreview) : PreviewUiState
    data class Error(
        val reason: PreviewErrorReason = PreviewErrorReason.UNAVAILABLE,
        val message: String? = null
    ) : PreviewUiState {
        constructor(isOffline: Boolean) : this(
            reason = if (isOffline) PreviewErrorReason.OFFLINE else PreviewErrorReason.UNAVAILABLE
        )

        val isOffline: Boolean
            get() = reason == PreviewErrorReason.OFFLINE
    }
}

object MediaCatalog {
    private val SIZE_NUMBER_REGEX = Regex("""\d+(\.\d+)?""")

    fun parseSizeMb(sizeLabel: String): Double {
        val cleaned = sizeLabel.trim().uppercase(Locale.US)
        val value = SIZE_NUMBER_REGEX.find(cleaned)?.value?.toDoubleOrNull() ?: 0.0
        return when {
            cleaned.contains("GB") -> value * 1024.0
            cleaned.contains("KB") -> value / 1024.0
            else -> value
        }
    }

    fun formatStorageMb(totalMb: Double): String {
        return if (totalMb >= 1024.0) {
            String.format(Locale.US, "%.1f GB", totalMb / 1024.0)
        } else {
            "${totalMb.toInt()} MB"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 1.0) {
            val kb = (bytes / 1024.0).toInt().coerceAtLeast(1)
            "$kb KB"
        } else {
            formatStorageMb(mb)
        }
    }

    val presetFolders = listOf(
        "Movies/VideoSaver",
        "Download/SavePocket",
        "Music/SavePocket",
        "DCIM/SavePocket"
    )
}
