package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = :status ORDER BY createdAt ASC")
    suspend fun getByStatus(status: String): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DownloadEntity>)

    @Query("UPDATE downloads SET progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: Long, progress: Int)

    @Query("UPDATE downloads SET status = :status, progress = :progress WHERE id = :id")
    suspend fun updateStatusAndProgress(id: Long, status: String, progress: Int)

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            progress = :progress,
            stageBeforePause = :stageBeforePause
        WHERE id = :id
        """
    )
    suspend fun updatePauseState(
        id: Long,
        status: String,
        progress: Int,
        stageBeforePause: String?
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            progress = :progress,
            errorMessage = :errorMessage,
            stageBeforePause = NULL
        WHERE id = :id
        """
    )
    suspend fun updateStatusWithError(
        id: Long,
        status: String,
        progress: Int,
        errorMessage: String?
    )

    @Query(
        """
        UPDATE downloads
        SET localFilePath = :localFilePath,
            outputUri = :outputUri,
            savedFolderLabel = :savedFolderLabel,
            mimeType = :mimeType,
            actualSizeBytes = :actualSizeBytes,
            sizeLabel = :sizeLabel
        WHERE id = :id
        """
    )
    suspend fun updateOutputMetadata(
        id: Long,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long,
        sizeLabel: String
    )

    @Query(
        """
        UPDATE downloads
        SET status = 'SAVED',
            progress = 100,
            ffmpegEnabled = 0,
            errorMessage = NULL,
            stageBeforePause = NULL,
            localFilePath = :localFilePath,
            outputUri = :outputUri,
            savedFolderLabel = :savedFolderLabel,
            mimeType = :mimeType,
            actualSizeBytes = :actualSizeBytes,
            sizeLabel = :sizeLabel,
            duration = :duration,
            durationSeconds = :durationSeconds
        WHERE id = :id
        """
    )
    suspend fun markSavedOutput(
        id: Long,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long,
        sizeLabel: String,
        duration: String,
        durationSeconds: Int
    )

    @Query(
        """
        UPDATE downloads
        SET formatLabel = :formatLabel,
            sizeLabel = :sizeLabel,
            category = :category,
            status = :status,
            progress = :progress,
            ffmpegEnabled = :ffmpegEnabled
        WHERE id = :id
        """
    )
    suspend fun finalizeConvertedItem(
        id: Long,
        formatLabel: String,
        sizeLabel: String,
        category: String,
        status: String,
        progress: Int,
        ffmpegEnabled: Boolean
    )

    @Query(
        """
        UPDATE downloads
        SET formatLabel = :formatLabel,
            sizeLabel = :sizeLabel,
            category = :category,
            status = :status,
            progress = :progress,
            ffmpegEnabled = :ffmpegEnabled,
            localFilePath = :localFilePath,
            outputUri = :outputUri,
            savedFolderLabel = :savedFolderLabel,
            mimeType = :mimeType,
            actualSizeBytes = :actualSizeBytes,
            errorMessage = NULL,
            stageBeforePause = NULL
        WHERE id = :id
        """
    )
    suspend fun finalizeConvertedItemWithOutput(
        id: Long,
        formatLabel: String,
        sizeLabel: String,
        category: String,
        status: String,
        progress: Int,
        ffmpegEnabled: Boolean,
        localFilePath: String?,
        outputUri: String?,
        savedFolderLabel: String,
        mimeType: String,
        actualSizeBytes: Long
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            progress = :progress,
            ffmpegEnabled = :ffmpegEnabled,
            ffmpegMode = :ffmpegMode,
            targetContainer = :targetContainer,
            ffmpegSummary = :ffmpegSummary,
            removeOriginalAfterConvert = :removeOriginalAfterConvert,
            errorMessage = NULL,
            stageBeforePause = NULL
        WHERE id = :id
        """
    )
    suspend fun startExistingConversion(
        id: Long,
        status: String,
        progress: Int,
        ffmpegEnabled: Boolean,
        ffmpegMode: String,
        targetContainer: String,
        ffmpegSummary: String,
        removeOriginalAfterConvert: Boolean
    )

    @Query(
        """
        UPDATE downloads
        SET status = 'SAVED',
            progress = 100,
            ffmpegEnabled = 0,
            errorMessage = NULL,
            stageBeforePause = NULL
        WHERE id = :id
        """
    )
    suspend fun restoreSavedItem(id: Long)

    @Query("DELETE FROM downloads WHERE id = :id AND status = 'QUEUED'")
    suspend fun deleteQueuedById(id: Long): Int

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)
}
