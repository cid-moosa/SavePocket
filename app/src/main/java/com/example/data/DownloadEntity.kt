package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val channel: String,
    val duration: String,
    val formatLabel: String,
    val sizeLabel: String,
    val thumbnailUrl: String,
    val sourceUrl: String,
    val category: String,
    val status: String,
    val progress: Int,
    val includeSubtitles: Boolean = true,
    val saveCoverPicture: Boolean = false,
    val ffmpegEnabled: Boolean = false,
    val ffmpegMode: String = FfmpegMode.TRANSCODE.name,
    val targetContainer: String = FfmpegContainer.MP4.label,
    val ffmpegSummary: String = "",
    val removeOriginalAfterConvert: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val localFilePath: String? = null,
    val outputUri: String? = null,
    val savedFolderLabel: String = "",
    val mimeType: String = "",
    val durationSeconds: Int = 0,
    val actualSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val ytDlpOptionsJson: String = "",
    val ffmpegOptionsJson: String = "",
    val stageBeforePause: String? = null
) {
    val mediaCategory: MediaCategory
        get() = runCatching { MediaCategory.valueOf(category) }.getOrDefault(MediaCategory.VIDEO)

    val downloadStatus: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.SAVED)

    val parsedFfmpegMode: FfmpegMode
        get() = runCatching { FfmpegMode.valueOf(ffmpegMode) }.getOrDefault(FfmpegMode.TRANSCODE)

    val parsedStageBeforePause: DownloadStatus?
        get() = stageBeforePause?.let { runCatching { DownloadStatus.valueOf(it) }.getOrNull() }
}
