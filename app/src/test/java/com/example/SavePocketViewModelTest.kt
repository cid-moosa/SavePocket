package com.example

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEntity
import com.example.data.DownloadRepository
import com.example.data.DownloadStatus
import com.example.data.FfmpegMode
import com.example.data.LinkNotice
import com.example.data.MediaCategory
import com.example.data.PreferredPlayerMode
import com.example.data.PreferencesRepository
import com.example.data.SavePocketDatabase
import com.example.data.UrlValidationState
import com.example.engine.DownloadOrchestrator
import com.example.ui.SavePocketViewModel
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ButtonColorStyle
import com.example.ui.theme.CardStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavePocketViewModelTest {

    private lateinit var app: Application
    private lateinit var database: SavePocketDatabase
    private lateinit var downloadRepository: DownloadRepository
    private lateinit var preferencesRepository: PreferencesRepository
    private lateinit var downloadOrchestrator: DownloadOrchestrator
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: SavePocketViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = SavePocketDatabase.getInstance(app)
        downloadRepository = DownloadRepository(database.downloadDao())
        preferencesRepository = PreferencesRepository(app)
        downloadOrchestrator = DownloadOrchestrator.getInstance(app)

        runBlocking(Dispatchers.IO) {
            database.clearAllTables()
            preferencesRepository.resetAllSettings()
            preferencesRepository.setHasCompletedOnboarding(false)
        }

        viewModelStore = ViewModelStore()
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = this@SavePocketViewModelTest.viewModelStore
        }
        viewModel = ViewModelProvider(
            owner,
            SavePocketViewModel.Factory(app)
        )[SavePocketViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        shadowOf(app.mainLooper).idle()
        runBlocking(Dispatchers.IO) {
            database.clearAllTables()
            preferencesRepository.resetAllSettings()
        }
        shadowOf(app.mainLooper).idle()
    }

    private suspend fun awaitUntil(timeoutMs: Long = 5_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(app.mainLooper).idle()
            if (predicate()) return
            delay(20)
        }
        shadowOf(app.mainLooper).idle()
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", predicate())
    }

    @Test
    fun `onUrlChanged validates YouTube with playlist, non-YouTube URLs, and malformed text`() {
        viewModel.onUrlChanged("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        val ytValid = viewModel.homeUiFlow.value.urlValidation
        assertTrue(ytValid is UrlValidationState.Valid)
        ytValid as UrlValidationState.Valid
        assertEquals("YouTube", ytValid.platformLabel)
        assertFalse(ytValid.isPlaylist)

        viewModel.onUrlChanged("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123456&index=2")
        val playlistValid = viewModel.homeUiFlow.value.urlValidation
        assertTrue(playlistValid is UrlValidationState.Valid)
        playlistValid as UrlValidationState.Valid
        assertEquals("YouTube", playlistValid.platformLabel)
        assertTrue(playlistValid.isPlaylist)
        assertTrue(playlistValid.normalizedUrl.contains("list=PL123456"))

        viewModel.onUrlChanged("https://www.tiktok.com/@creator/video/7341234567890")
        val tiktokValid = viewModel.homeUiFlow.value.urlValidation
        assertTrue(tiktokValid is UrlValidationState.Valid)
        assertEquals("TikTok", (tiktokValid as UrlValidationState.Valid).platformLabel)

        viewModel.onUrlChanged("https://vimeo.com/123456789")
        val vimeoValid = viewModel.homeUiFlow.value.urlValidation
        assertTrue(vimeoValid is UrlValidationState.Valid)
        assertEquals("Vimeo", (vimeoValid as UrlValidationState.Valid).platformLabel)

        for (malformed in listOf("not a url", "ftp://example.com/file.mp4", "https://localhost/video.mp4")) {
            viewModel.onUrlChanged(malformed)
            assertTrue(
                "Expected Invalid for '$malformed'",
                viewModel.homeUiFlow.value.urlValidation is UrlValidationState.Invalid
            )
        }

        viewModel.onUrlChanged("   ")
        assertEquals(UrlValidationState.Empty, viewModel.homeUiFlow.value.urlValidation)
    }

    @Test
    fun `onClipboardWindowFocusCheck auto-pastes when blank and never overwrites non-blank input`() {
        assertEquals("", viewModel.homeUiFlow.value.urlInput)

        viewModel.onClipboardWindowFocusCheck("Look at this clip https://www.tiktok.com/@user/video/987654321!")
        assertEquals(
            "https://www.tiktok.com/@user/video/987654321",
            viewModel.homeUiFlow.value.urlInput
        )
        assertTrue(viewModel.homeUiFlow.value.urlValidation is UrlValidationState.Valid)
        assertEquals(LinkNotice.CLIPBOARD_AUTO_PASTED, viewModel.homeUiFlow.value.linkNotice)

        // Existing non-blank valid URL must never be overwritten
        viewModel.onUrlChanged("https://vimeo.com/123456789")
        viewModel.onClipboardWindowFocusCheck("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals("https://vimeo.com/123456789", viewModel.homeUiFlow.value.urlInput)

        // Even partial/invalid non-blank user text must never be overwritten
        viewModel.onUrlChanged("my partial draft")
        viewModel.onClipboardWindowFocusCheck("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals("my partial draft", viewModel.homeUiFlow.value.urlInput)
    }

    @Test
    fun `onOpenFfmpegWindowForNewDownload does not persist ffmpeg enabled until onApplyFfmpegWindow`() = runBlocking {
        val prefsCollector: Job = launch { viewModel.preferencesFlow.collect {} }
        try {
            yield()
            awaitUntil { !viewModel.preferencesFlow.value.ffmpeg.enabled }
            assertFalse(viewModel.preferencesFlow.value.ffmpeg.enabled)

            viewModel.onOpenFfmpegWindowForNewDownload()
            assertTrue(viewModel.ffmpegWindowFlow.value.isOpen)
            assertNull(viewModel.ffmpegWindowFlow.value.targetExistingItem)

            // Let any pending dispatches settle and verify ffmpeg.enabled is still false
            shadowOf(app.mainLooper).idle()
            delay(50)
            shadowOf(app.mainLooper).idle()
            assertFalse(viewModel.preferencesFlow.value.ffmpeg.enabled)

            // Closing without applying still does not persist ffmpeg.enabled = true
            viewModel.onCloseFfmpegWindow()
            assertFalse(viewModel.ffmpegWindowFlow.value.isOpen)
            assertFalse(viewModel.preferencesFlow.value.ffmpeg.enabled)

            // Re-open and apply -> now persists ffmpeg.enabled = true
            viewModel.onOpenFfmpegWindowForNewDownload()
            viewModel.onApplyFfmpegWindow()
            assertFalse(viewModel.ffmpegWindowFlow.value.isOpen)
            awaitUntil { viewModel.preferencesFlow.value.ffmpeg.enabled }
            assertTrue(viewModel.preferencesFlow.value.ffmpeg.enabled)
        } finally {
            prefsCollector.cancel()
        }
    }

    @Test
    fun `deferred delete hides item immediately, undo restores exact id, dismiss commits DB deletion`() = runBlocking {
        val downloadsCollector: Job = launch { viewModel.downloadsUiFlow.collect {} }
        try {
            val savedId = downloadRepository.insert(
                DownloadEntity(
                    title = "Saved Tutorial",
                    channel = "Maker Lab",
                    duration = "06:15",
                    formatLabel = "HD Video",
                    sizeLabel = "80 MB",
                    thumbnailUrl = "",
                    sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    category = MediaCategory.VIDEO.name,
                    status = DownloadStatus.SAVED.name,
                    progress = 100,
                    savedFolderLabel = "Movies/VideoSaver"
                )
            )
            awaitUntil { viewModel.downloadsUiFlow.value.filteredSavedDownloads.any { it.id == savedId } }
            val savedItem = viewModel.downloadsUiFlow.value.filteredSavedDownloads.first { it.id == savedId }

            // Trigger deferred delete
            viewModel.onDeleteSavedItem(savedItem)
            awaitUntil {
                viewModel.downloadsUiFlow.value.filteredSavedDownloads.none { it.id == savedId } &&
                    viewModel.downloadsUiFlow.value.recentlyDeletedItem?.id == savedId
            }

            // DB row must remain intact while undo banner is active
            val dbRowWhilePending = downloadRepository.getById(savedId)
            assertNotNull(dbRowWhilePending)
            assertEquals(savedId, dbRowWhilePending!!.id)

            // Undo restores exact item with preserved id
            viewModel.onUndoDelete()
            awaitUntil {
                viewModel.downloadsUiFlow.value.recentlyDeletedItem == null &&
                    viewModel.downloadsUiFlow.value.filteredSavedDownloads.any { it.id == savedId }
            }
            val restoredItem = viewModel.downloadsUiFlow.value.filteredSavedDownloads.first { it.id == savedId }
            assertEquals(savedId, restoredItem.id)
            assertEquals("Saved Tutorial", restoredItem.title)
            assertNotNull(downloadRepository.getById(savedId))

            // Delete again and dismiss undo -> commits deletion to DB
            viewModel.onDeleteSavedItem(restoredItem)
            awaitUntil { viewModel.downloadsUiFlow.value.recentlyDeletedItem?.id == savedId }
            viewModel.onDismissUndoDelete()
            awaitUntil {
                viewModel.downloadsUiFlow.value.recentlyDeletedItem == null &&
                    downloadRepository.getById(savedId) == null &&
                    viewModel.downloadsUiFlow.value.filteredSavedDownloads.none { it.id == savedId }
            }
            assertNull(downloadRepository.getById(savedId))
            assertTrue(viewModel.downloadsUiFlow.value.filteredSavedDownloads.none { it.id == savedId })
        } finally {
            downloadsCollector.cancel()
        }
    }

    @Test
    fun `cancelItem on existing SAVED item undergoing conversion restores SAVED status instead of deleting`() = runBlocking {
        val downloadsCollector: Job = launch { viewModel.downloadsUiFlow.collect {} }
        try {
            val existingLocalPath = "${app.filesDir.absolutePath}/existing_saved.mkv"
            val itemId = downloadRepository.insert(
                DownloadEntity(
                    title = "Existing Saved Video",
                    channel = "Creator",
                    duration = "04:00",
                    formatLabel = "HD Video",
                    sizeLabel = "64 MB",
                    thumbnailUrl = "",
                    sourceUrl = "https://vimeo.com/123456789",
                    category = MediaCategory.VIDEO.name,
                    status = DownloadStatus.TRANSCODING.name,
                    progress = 42,
                    ffmpegEnabled = true,
                    ffmpegMode = FfmpegMode.TRANSCODE.name,
                    targetContainer = "MP4",
                    ffmpegSummary = "MP4 · H.264 + AAC",
                    removeOriginalAfterConvert = true,
                    localFilePath = existingLocalPath,
                    savedFolderLabel = "Movies/VideoSaver"
                )
            )
            awaitUntil { viewModel.downloadsUiFlow.value.activeDownload?.id == itemId }
            val convertingItem = viewModel.downloadsUiFlow.value.activeDownload!!

            viewModel.onCancelActiveDownload(convertingItem)

            awaitUntil {
                val row = downloadRepository.getById(itemId)
                row != null &&
                    row.downloadStatus == DownloadStatus.SAVED &&
                    viewModel.downloadsUiFlow.value.filteredSavedDownloads.any { it.id == itemId }
            }
            val restored = downloadRepository.getById(itemId)
            assertNotNull(restored)
            assertEquals(DownloadStatus.SAVED, restored!!.downloadStatus)
            assertEquals(100, restored.progress)
            assertFalse(restored.ffmpegEnabled)
            assertEquals(existingLocalPath, restored.localFilePath)
            assertTrue(viewModel.downloadsUiFlow.value.filteredSavedDownloads.any { it.id == itemId })
        } finally {
            downloadsCollector.cancel()
        }
    }

    @Test
    fun `onCancelQueuedItem removes only the targeted queued item cleanly`() = runBlocking {
        val downloadsCollector: Job = launch { viewModel.downloadsUiFlow.collect {} }
        try {
            val activeId = downloadRepository.insert(
                DownloadEntity(
                    title = "Active Item",
                    channel = "Channel",
                    duration = "02:00",
                    formatLabel = "HD Video",
                    sizeLabel = "30 MB",
                    thumbnailUrl = "",
                    sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    category = MediaCategory.VIDEO.name,
                    status = DownloadStatus.DOWNLOADING.name,
                    progress = 20,
                    createdAt = 1_000L
                )
            )
            val queuedTargetId = downloadRepository.insert(
                DownloadEntity(
                    title = "Queued Target",
                    channel = "Channel",
                    duration = "03:00",
                    formatLabel = "Data Saver",
                    sizeLabel = "20 MB",
                    thumbnailUrl = "",
                    sourceUrl = "https://vimeo.com/111111",
                    category = MediaCategory.VIDEO.name,
                    status = DownloadStatus.QUEUED.name,
                    progress = 0,
                    createdAt = 2_000L
                )
            )
            val queuedSurvivorId = downloadRepository.insert(
                DownloadEntity(
                    title = "Queued Survivor",
                    channel = "Channel",
                    duration = "05:00",
                    formatLabel = "Audio MP3",
                    sizeLabel = "8 MB",
                    thumbnailUrl = "",
                    sourceUrl = "https://soundcloud.com/artist/track",
                    category = MediaCategory.AUDIO.name,
                    status = DownloadStatus.QUEUED.name,
                    progress = 0,
                    createdAt = 3_000L
                )
            )

            awaitUntil {
                viewModel.downloadsUiFlow.value.queuedDownloads.map { it.id }
                    .containsAll(listOf(queuedTargetId, queuedSurvivorId))
            }
            val targetItem = viewModel.downloadsUiFlow.value.queuedDownloads.first { it.id == queuedTargetId }

            viewModel.onCancelQueuedItem(targetItem)

            awaitUntil {
                downloadRepository.getById(queuedTargetId) == null &&
                    viewModel.downloadsUiFlow.value.queuedDownloads.none { it.id == queuedTargetId }
            }

            assertNull(downloadRepository.getById(queuedTargetId))
            assertNotNull(downloadRepository.getById(queuedSurvivorId))
            assertNotNull(downloadRepository.getById(activeId))
            assertEquals(listOf(queuedSurvivorId), viewModel.downloadsUiFlow.value.queuedDownloads.map { it.id })
        } finally {
            downloadsCollector.cancel()
        }
    }

    @Test
    fun `onboarding flow shows after boot splash until onCompleteOnboarding is called`() = runBlocking {
        val onboardingCollector: Job = launch { viewModel.shouldShowOnboardingFlow.collect {} }
        val prefsCollector: Job = launch { viewModel.preferencesFlow.collect {} }
        try {
            yield()
            assertFalse(viewModel.shouldShowOnboardingFlow.value)

            viewModel.onBootSplashCompleted()
            awaitUntil { viewModel.shouldShowOnboardingFlow.value }
            assertTrue(viewModel.shouldShowOnboardingFlow.value)

            viewModel.onCompleteOnboarding()
            awaitUntil {
                !viewModel.shouldShowOnboardingFlow.value &&
                    viewModel.preferencesFlow.value.hasCompletedOnboarding
            }
            assertFalse(viewModel.shouldShowOnboardingFlow.value)
            assertTrue(viewModel.preferencesFlow.value.hasCompletedOnboarding)
        } finally {
            onboardingCollector.cancel()
            prefsCollector.cancel()
        }
    }

    @Test
    fun `backgroundStyle, preferredPlayerMode, and resetAllSettings update and restore defaults`() = runBlocking {
        val prefsCollector: Job = launch { viewModel.preferencesFlow.collect {} }
        val appearanceCollector: Job = launch { viewModel.themeAppearanceFlow.collect {} }
        try {
            yield()
            viewModel.onSelectThemeMode(ThemeMode.LIGHT)
            viewModel.onSelectAccentPalette(AccentPalette.ROYAL_BLUE)
            viewModel.onSelectBackgroundStyle(BackgroundStyle.DEEP_OCEAN)
            viewModel.onSelectButtonColorStyle(ButtonColorStyle.VIOLET)
            viewModel.onSelectCardStyle(CardStyle.OUTLINED)
            viewModel.onSelectPreferredPlayerMode(PreferredPlayerMode.EXTERNAL)
            viewModel.onSelectFolder("Music/CustomFolder", null)

            awaitUntil {
                viewModel.themeAppearanceFlow.value.backgroundStyle == BackgroundStyle.DEEP_OCEAN &&
                    viewModel.themeAppearanceFlow.value.themeMode == ThemeMode.LIGHT &&
                    viewModel.themeAppearanceFlow.value.accentPalette == AccentPalette.ROYAL_BLUE &&
                    viewModel.themeAppearanceFlow.value.buttonColorStyle == ButtonColorStyle.VIOLET &&
                    viewModel.themeAppearanceFlow.value.cardStyle == CardStyle.OUTLINED &&
                    viewModel.preferencesFlow.value.preferredPlayerMode == PreferredPlayerMode.EXTERNAL &&
                    viewModel.preferencesFlow.value.downloadFolder == "Music/CustomFolder"
            }

            // Open and dismiss reset dialog without changing preferences
            viewModel.onOpenResetDialog()
            assertTrue(viewModel.settingsUiFlow.value.showResetConfirmDialog)
            viewModel.onDismissResetDialog()
            assertFalse(viewModel.settingsUiFlow.value.showResetConfirmDialog)
            assertEquals(BackgroundStyle.DEEP_OCEAN, viewModel.preferencesFlow.value.backgroundStyle)

            // Confirm reset restores defaults while keeping onboarding completed
            viewModel.onOpenResetDialog()
            viewModel.onConfirmResetAllSettings()
            awaitUntil {
                !viewModel.settingsUiFlow.value.showResetConfirmDialog &&
                    viewModel.settingsUiFlow.value.showResetSuccessMessage &&
                    viewModel.preferencesFlow.value.backgroundStyle == BackgroundStyle.DEFAULT &&
                    viewModel.preferencesFlow.value.themeMode == ThemeMode.DARK &&
                    viewModel.preferencesFlow.value.accentPalette == AccentPalette.CORAL &&
                    viewModel.preferencesFlow.value.buttonColorStyle == ButtonColorStyle.MATCH_ACCENT &&
                    viewModel.preferencesFlow.value.cardStyle == CardStyle.DEFAULT &&
                    viewModel.preferencesFlow.value.preferredPlayerMode == PreferredPlayerMode.INTERNAL &&
                    viewModel.preferencesFlow.value.downloadFolder == "Movies/VideoSaver" &&
                    viewModel.preferencesFlow.value.hasCompletedOnboarding
            }
        } finally {
            appearanceCollector.cancel()
            prefsCollector.cancel()
        }
    }
}
