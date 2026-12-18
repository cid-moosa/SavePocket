package com.example.data

import kotlinx.coroutines.flow.Flow

class DownloadRepository(private val dao: DownloadDao) {

    val downloadsFlow: Flow<List<DownloadEntity>> = dao.observeAllDownloads()

    suspend fun seedInitialDataIfNeeded() {
        // Fresh installs start empty without demo/sample rows.
    }

    suspend fun getById(id: Long): DownloadEntity? = dao.getById(id)

    suspend fun getQueuedItems(): List<DownloadEntity> = dao.getByStatus(DownloadStatus.QUEUED.name)

    suspend fun insert(item: DownloadEntity): Long = dao.insert(item)

    suspend fun updateProgress(id: Long, progress: Int) = dao.updateProgress(id, progress)

    suspend fun markStatus(id: Long, status: DownloadStatus, progress: Int) {
        dao.updateStatusAndProgress(id, status.name, progress)
    }

    suspend fun pauseItem(id: Long, stageBeforePause: DownloadStatus, progress: Int) {
        dao.updatePauseState(
            id = id,
            status = DownloadStatus.PAUSED.name,
            progress = progress,
            stageBeforePause = stageBeforePause.name
        )
    }

    suspend fun resumeFromPause(item: DownloadEntity) {
        val resumeStage = item.parsedStageBeforePause ?: DownloadStatus.DOWNLOADING
        dao.updatePauseState(
            id = item.id,
            status = resumeStage.name,
            progress = item.progress,
            stageBeforePause = null
        )
    }

    suspend fun markFailed(id: Long, errorMessage: String?, progress: Int = 0) {
        dao.updateStatusWithError(
            id = id,
            status = DownloadStatus.FAILED.name,
            progress = progress,
            errorMessage = errorMessage
        )
    }

    suspend fun clearErrorAndSetStatus(id: Long, status: DownloadStatus, progress: Int) {
        dao.updateStatusWithError(
            id = id,
            status = status.name,
            progress = progress,
            errorMessage = null
        )
    }

    suspend fun updateOutputMetadata(
        id: Long,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long,
        sizeLabel: String = MediaCatalog.formatBytes(actualSizeBytes)
    ) {
        dao.updateOutputMetadata(
            id = id,
            localFilePath = localFilePath,
            outputUri = outputUri,
            savedFolderLabel = savedFolderLabel,
            mimeType = mimeType,
            actualSizeBytes = actualSizeBytes,
            sizeLabel = sizeLabel
        )
    }

    suspend fun markSavedOutput(
        id: Long,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long,
        sizeLabel: String = MediaCatalog.formatBytes(actualSizeBytes),
        duration: String,
        durationSeconds: Int
    ) {
        dao.markSavedOutput(
            id = id,
            localFilePath = localFilePath,
            outputUri = outputUri,
            savedFolderLabel = savedFolderLabel,
            mimeType = mimeType,
            actualSizeBytes = actualSizeBytes,
            sizeLabel = sizeLabel,
            duration = duration,
            durationSeconds = durationSeconds
        )
    }

    suspend fun finalizeConvertedItem(
        id: Long,
        formatLabel: String,
        sizeLabel: String,
        category: MediaCategory,
        ffmpegEnabled: Boolean = false
    ) {
        dao.finalizeConvertedItem(
            id = id,
            formatLabel = formatLabel,
            sizeLabel = sizeLabel,
            category = category.name,
            status = DownloadStatus.SAVED.name,
            progress = 100,
            ffmpegEnabled = ffmpegEnabled
        )
    }

    suspend fun finalizeConvertedItemWithOutput(
        id: Long,
        formatLabel: String,
        sizeLabel: String,
        category: MediaCategory,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long,
        ffmpegEnabled: Boolean = false
    ) {
        dao.finalizeConvertedItemWithOutput(
            id = id,
            formatLabel = formatLabel,
            sizeLabel = sizeLabel,
            category = category.name,
            status = DownloadStatus.SAVED.name,
            progress = 100,
            ffmpegEnabled = ffmpegEnabled,
            localFilePath = localFilePath,
            outputUri = outputUri,
            savedFolderLabel = savedFolderLabel,
            mimeType = mimeType,
            actualSizeBytes = actualSizeBytes
        )
    }

    suspend fun startExistingConversion(
        id: Long,
        status: DownloadStatus,
        progress: Int,
        ffmpegEnabled: Boolean,
        ffmpegMode: FfmpegMode,
        targetContainer: String,
        ffmpegSummary: String,
        removeOriginalAfterConvert: Boolean
    ) {
        dao.startExistingConversion(
            id = id,
            status = status.name,
            progress = progress,
            ffmpegEnabled = ffmpegEnabled,
            ffmpegMode = ffmpegMode.name,
            targetContainer = targetContainer,
            ffmpegSummary = ffmpegSummary,
            removeOriginalAfterConvert = removeOriginalAfterConvert
        )
    }

    suspend fun restoreSavedItem(id: Long) {
        dao.restoreSavedItem(id)
    }

    suspend fun cancelQueuedItem(id: Long): Boolean {
        return dao.deleteQueuedById(id) > 0
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}
