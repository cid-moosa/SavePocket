package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEntity
import com.example.data.DownloadRepository
import com.example.data.DownloadStatus
import com.example.data.MediaCategory
import com.example.data.SavePocketDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavePocketDatabaseMigrationTest {

    private var openedDb: SavePocketDatabase? = null

    @After
    fun tearDown() {
        openedDb?.close()
        openedDb = null
    }

    @Test
    fun `migrates version 2 database to version 3 preserving rows and setting defaults`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v2_to_v3.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        createV2Database(dbFile)

        val roomDb = Room.databaseBuilder(context, SavePocketDatabase::class.java, dbName)
            .addMigrations(SavePocketDatabase.MIGRATION_1_2, SavePocketDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        openedDb = roomDb

        val dao = roomDb.downloadDao()
        val items = dao.observeAllDownloads().first()
        assertEquals(1, items.size)

        val migrated = items.first()
        assertEquals("Legacy Video", migrated.title)
        assertEquals("Legacy Channel", migrated.channel)
        assertEquals(DownloadStatus.SAVED, migrated.downloadStatus)
        assertNull(migrated.localFilePath)
        assertNull(migrated.outputUri)
        assertEquals("", migrated.savedFolderLabel)
        assertEquals("", migrated.mimeType)
        assertEquals(0, migrated.durationSeconds)
        assertEquals(0L, migrated.actualSizeBytes)
        assertNull(migrated.errorMessage)
        assertEquals("", migrated.ytDlpOptionsJson)
        assertEquals("", migrated.ffmpegOptionsJson)
        assertNull(migrated.stageBeforePause)

        // Verify new v3 columns can be written and queried
        val repo = DownloadRepository(dao)
        repo.markSavedOutput(
            id = migrated.id,
            localFilePath = "/storage/emulated/0/Movies/VideoSaver/legacy.mp4",
            outputUri = "content://media/external/video/media/42",
            savedFolderLabel = "Movies/VideoSaver",
            mimeType = "video/mp4",
            actualSizeBytes = 12_345_678L,
            duration = "04:12",
            durationSeconds = 252
        )

        val updated = repo.getById(migrated.id)
        assertNotNull(updated)
        assertEquals("/storage/emulated/0/Movies/VideoSaver/legacy.mp4", updated!!.localFilePath)
        assertEquals("content://media/external/video/media/42", updated.outputUri)
        assertEquals("Movies/VideoSaver", updated.savedFolderLabel)
        assertEquals("video/mp4", updated.mimeType)
        assertEquals(12_345_678L, updated.actualSizeBytes)
        assertEquals(252, updated.durationSeconds)

        roomDb.close()
        openedDb = null
        dbFile.delete()
    }

    @Test
    fun `fresh repository starts empty and supports pause resume failure and queue cancellation`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SavePocketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDb = db

        val repo = DownloadRepository(db.downloadDao())
        repo.seedInitialDataIfNeeded()
        assertEquals(0, repo.downloadsFlow.first().size)

        val activeId = repo.insert(
            DownloadEntity(
                title = "Active Download",
                channel = "Creator",
                duration = "03:00",
                formatLabel = "HD Video",
                sizeLabel = "40 MB",
                thumbnailUrl = "",
                sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                category = MediaCategory.VIDEO.name,
                status = DownloadStatus.TRANSCODING.name,
                progress = 55
            )
        )

        repo.pauseItem(activeId, DownloadStatus.TRANSCODING, 55)
        val paused = repo.getById(activeId)!!
        assertEquals(DownloadStatus.PAUSED, paused.downloadStatus)
        assertEquals(DownloadStatus.TRANSCODING, paused.parsedStageBeforePause)

        repo.resumeFromPause(paused)
        val resumed = repo.getById(activeId)!!
        assertEquals(DownloadStatus.TRANSCODING, resumed.downloadStatus)
        assertNull(resumed.stageBeforePause)

        repo.markFailed(activeId, "Network timeout", 55)
        val failed = repo.getById(activeId)!!
        assertEquals(DownloadStatus.FAILED, failed.downloadStatus)
        assertEquals("Network timeout", failed.errorMessage)

        repo.restoreSavedItem(activeId)
        val restored = repo.getById(activeId)!!
        assertEquals(DownloadStatus.SAVED, restored.downloadStatus)
        assertEquals(100, restored.progress)
        assertNull(restored.errorMessage)

        val queuedId = repo.insert(
            DownloadEntity(
                title = "Queued Item",
                channel = "Creator",
                duration = "01:00",
                formatLabel = "Audio MP3",
                sizeLabel = "4 MB",
                thumbnailUrl = "",
                sourceUrl = "https://www.instagram.com/reel/abc/",
                category = MediaCategory.AUDIO.name,
                status = DownloadStatus.QUEUED.name,
                progress = 0
            )
        )
        assertTrue(repo.cancelQueuedItem(queuedId))
        assertNull(repo.getById(queuedId))
    }

    private fun createV2Database(dbFile: File) {
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.use { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `downloads` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `channel` TEXT NOT NULL,
                    `duration` TEXT NOT NULL,
                    `formatLabel` TEXT NOT NULL,
                    `sizeLabel` TEXT NOT NULL,
                    `thumbnailUrl` TEXT NOT NULL,
                    `sourceUrl` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `progress` INTEGER NOT NULL,
                    `includeSubtitles` INTEGER NOT NULL,
                    `saveCoverPicture` INTEGER NOT NULL,
                    `ffmpegEnabled` INTEGER NOT NULL,
                    `ffmpegMode` TEXT NOT NULL,
                    `targetContainer` TEXT NOT NULL,
                    `ffmpegSummary` TEXT NOT NULL,
                    `removeOriginalAfterConvert` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO downloads (
                    id, title, channel, duration, formatLabel, sizeLabel, thumbnailUrl,
                    sourceUrl, category, status, progress, includeSubtitles, saveCoverPicture,
                    ffmpegEnabled, ffmpegMode, targetContainer, ffmpegSummary,
                    removeOriginalAfterConvert, createdAt
                ) VALUES (
                    1, 'Legacy Video', 'Legacy Channel', '04:12', 'HD Video', '45 MB', '',
                    'https://www.youtube.com/watch?v=dQw4w9WgXcQ', 'VIDEO', 'SAVED', 100,
                    1, 0, 0, 'TRANSCODE', 'MP4', '', 1, 1700000000000
                )
                """.trimIndent()
            )
            db.version = 2
        }
    }
}
