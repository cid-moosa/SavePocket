package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.DownloadEntity
import com.example.data.DownloadStatus
import com.example.data.FfmpegAudioCodec
import com.example.data.FfmpegContainer
import com.example.data.FfmpegOptions
import com.example.data.FfmpegVideoCodec
import com.example.data.MediaCategory
import com.example.data.PreferredPlayerMode
import com.example.data.UrlValidationState
import com.example.data.UserPreferences
import com.example.engine.TransferTelemetry
import com.example.ui.DownloadsUiState
import com.example.ui.HomeUiState
import com.example.ui.SettingsUiState
import com.example.ui.components.FreshStartSetupDialog
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FfmpegConfigScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ButtonColorStyle
import com.example.ui.theme.CardStyle
import com.example.ui.theme.SavePocketTheme
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavePocketUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val noOpNestedScroll = object : NestedScrollConnection {}

    @Test
    fun `homeScreen renders inline valid badges for YouTube and non-YouTube URLs, invalid error, and Download Now enabled state`() {
        var homeState by mutableStateOf(HomeUiState())

        composeRule.setContent {
            SavePocketTheme {
                HomeScreen(
                    homeState = homeState,
                    preferences = UserPreferences(),
                    bottomContentPadding = PaddingValues(0.dp),
                    nestedScrollConnection = noOpNestedScroll,
                    onUrlChanged = {},
                    onClearUrl = {},
                    onPasteLink = {},
                    onRetryPreviewFetch = {},
                    onSelectFormat = {},
                    onToggleMoreQualities = {},
                    onToggleFfmpegEnabled = {},
                    onUpdateFfmpegOptions = {},
                    onOpenFfmpegWindow = {},
                    onOpenAdvancedSheet = {},
                    onCloseAdvancedSheet = {},
                    onUpdateYtDlpOptions = {},
                    onResetYtDlpOptions = {},
                    onToggleClipEnabled = {},
                    onClipStartChanged = {},
                    onClipEndChanged = {},
                    onPlaylistItemsRangeChanged = {},
                    onDownloadNow = {},
                    onOpenDownloadsTab = {}
                )
            }
        }

        // Empty state: Download Now is disabled
        composeRule.onNodeWithTag("download_now_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("url_validation_indicator").assertIsDisplayed()

        // Valid YouTube link (+ playlist badge)
        composeRule.runOnUiThread {
            homeState = HomeUiState(
                urlInput = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123456",
                urlValidation = UrlValidationState.Valid(
                    normalizedUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123456",
                    platformLabel = "YouTube",
                    isPlaylist = true
                )
            )
        }
        composeRule.onNodeWithText("Valid link · YouTube").assertIsDisplayed()
        composeRule.onNodeWithText("Playlist").assertIsDisplayed()
        composeRule.onNodeWithTag("download_now_button").assertIsEnabled()

        // Valid non-YouTube link (TikTok)
        composeRule.runOnUiThread {
            homeState = HomeUiState(
                urlInput = "https://www.tiktok.com/@creator/video/7341234567890",
                urlValidation = UrlValidationState.Valid(
                    normalizedUrl = "https://www.tiktok.com/@creator/video/7341234567890",
                    platformLabel = "TikTok",
                    isPlaylist = false
                )
            )
        }
        composeRule.onNodeWithText("Valid link · TikTok").assertIsDisplayed()
        composeRule.onNodeWithTag("download_now_button").assertIsEnabled()

        // Invalid text disables Download Now and renders invalid URL error indicator
        composeRule.runOnUiThread {
            homeState = HomeUiState(
                urlInput = "not a link",
                urlValidation = UrlValidationState.Invalid("Enter a valid link starting with https://")
            )
        }
        composeRule.onNodeWithText("Invalid URL · Enter a valid link starting with https://").assertIsDisplayed()
        composeRule.onNodeWithTag("download_now_button").assertIsNotEnabled()

        // Starting download state temporarily disables Download Now
        composeRule.runOnUiThread {
            homeState = HomeUiState(
                urlInput = "https://vimeo.com/123456789",
                urlValidation = UrlValidationState.Valid(
                    normalizedUrl = "https://vimeo.com/123456789",
                    platformLabel = "Vimeo"
                ),
                isStartingDownload = true
            )
        }
        composeRule.onNodeWithTag("download_now_button").assertIsNotEnabled()
    }

    @Test
    fun `ffmpegConfigScreen filters WEBM codecs, disables REMUX for MP3, and uses Auto-remove original summary`() {
        var options by mutableStateOf(FfmpegOptions(enabled = true, removeSourceAfterConvert = true))

        composeRule.setContent {
            SavePocketTheme {
                FfmpegConfigScreen(
                    options = options,
                    targetItem = null,
                    initialShowAdvanced = true,
                    onUpdateOptions = { transform -> options = transform(options) },
                    onResetDefaults = { options = FfmpegOptions(enabled = true) },
                    onApplyAndConfirm = {},
                    onDismiss = {}
                )
            }
        }

        // Default MP4 summary mentions Auto-remove original and never hardcodes MKV
        composeRule.onNodeWithTag("ffmpeg_simple_summary_text")
            .assertTextContains("Auto-remove original", substring = true)
        val defaultSummary = options.buildSimpleSummary()
        assertTrue(defaultSummary.contains("Auto-remove original"))
        assertFalse(defaultSummary.contains("MKV"))

        // Select WEBM container -> video codecs filtered to VP9 & AV1, audio codecs filtered to Opus
        composeRule.onNodeWithTag("ffmpeg_container_webm").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(FfmpegContainer.WEBM, options.coerced().outputContainer)
        composeRule.onNodeWithTag("ffmpeg_simple_summary_text")
            .assertTextContains("Auto-remove original", substring = true)
        assertFalse(options.buildSimpleSummary().contains("MKV"))

        composeRule.onNodeWithTag("ffmpeg_vcodec_vp9").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ffmpeg_vcodec_av1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ffmpeg_vcodec_h264").assertDoesNotExist()
        composeRule.onNodeWithTag("ffmpeg_vcodec_h265").assertDoesNotExist()

        composeRule.onNodeWithTag("ffmpeg_acodec_opus").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ffmpeg_acodec_aac").assertDoesNotExist()
        composeRule.onNodeWithTag("ffmpeg_acodec_mp3").assertDoesNotExist()
        composeRule.onNodeWithTag("ffmpeg_acodec_flac").assertDoesNotExist()

        // Select MP3 container -> REMUX disabled, video codecs hidden, only MP3 audio codec shown
        composeRule.onNodeWithTag("ffmpeg_container_mp3").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(FfmpegContainer.MP3, options.coerced().outputContainer)
        assertEquals(FfmpegAudioCodec.MP3, options.coerced().audioCodec)
        composeRule.onNodeWithTag("ffmpeg_simple_summary_text")
            .assertTextContains("MP3 Audio (MP3) · Auto-remove original", substring = false)

        composeRule.onNodeWithTag("ffmpeg_mode_remux").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("ffmpeg_mode_transcode").performScrollTo().assertIsEnabled()

        for (vCodec in FfmpegVideoCodec.entries) {
            composeRule.onNodeWithTag("ffmpeg_vcodec_${vCodec.name.lowercase()}").assertDoesNotExist()
        }

        composeRule.onNodeWithTag("ffmpeg_acodec_mp3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ffmpeg_acodec_aac").assertDoesNotExist()
        composeRule.onNodeWithTag("ffmpeg_acodec_opus").assertDoesNotExist()
        composeRule.onNodeWithTag("ffmpeg_acodec_flac").assertDoesNotExist()
    }

    @Test
    fun `downloadsScreen renders queued cancel callback, WAITING_FOR_WIFI status, and OfflineMediaPlayerSheet folder and close`() {
        val activeWifiWaiting = DownloadEntity(
            id = 10L,
            title = "Nature Documentary",
            channel = "EarthTV",
            duration = "10:00",
            formatLabel = "HD Video",
            sizeLabel = "142 MB",
            thumbnailUrl = "",
            sourceUrl = "https://vimeo.com/123456",
            category = MediaCategory.VIDEO.name,
            status = DownloadStatus.WAITING_FOR_WIFI.name,
            progress = 15
        )
        val queuedItem = DownloadEntity(
            id = 22L,
            title = "Queued Podcast Episode",
            channel = "Tech Radio",
            duration = "45:00",
            formatLabel = "Audio MP3",
            sizeLabel = "18 MB",
            thumbnailUrl = "",
            sourceUrl = "https://soundcloud.com/tech/ep1",
            category = MediaCategory.AUDIO.name,
            status = DownloadStatus.QUEUED.name,
            progress = 0
        )
        val savedItemWithCustomFolder = DownloadEntity(
            id = 33L,
            title = "Offline Music Track",
            channel = "Indie Artist",
            duration = "03:20",
            formatLabel = "Audio MP3",
            sizeLabel = "6 MB",
            thumbnailUrl = "",
            sourceUrl = "https://soundcloud.com/indie/track",
            category = MediaCategory.AUDIO.name,
            status = DownloadStatus.SAVED.name,
            progress = 100,
            savedFolderLabel = "Music/CustomFolder"
        )

        var cancelledQueued: DownloadEntity? = null
        var closedPlayer = false
        var downloadsState by mutableStateOf(
            DownloadsUiState(
                activeDownload = activeWifiWaiting,
                queuedDownloads = listOf(queuedItem),
                savedDownloads = listOf(savedItemWithCustomFolder),
                filteredSavedDownloads = listOf(savedItemWithCustomFolder),
                showMoreQueue = true,
                playingItem = null
            )
        )

        composeRule.setContent {
            SavePocketTheme {
                DownloadsScreen(
                    state = downloadsState,
                    downloadFolder = "Movies/VideoSaver",
                    bottomContentPadding = PaddingValues(0.dp),
                    nestedScrollConnection = noOpNestedScroll,
                    onToggleSearch = {},
                    onSearchQueryChanged = {},
                    onToggleShowMoreQueue = {},
                    onSelectFilter = {},
                    onTogglePauseResumeRetry = {},
                    onCancelActiveDownload = {},
                    onPlayItem = {},
                    onConvertItem = {},
                    onClosePlayer = { closedPlayer = true },
                    onDeleteSavedItem = {},
                    onUndoDelete = {},
                    onCancelQueuedItem = { cancelledQueued = it }
                )
            }
        }

        // WAITING_FOR_WIFI fallback copy and active network telemetry badge
        composeRule.onNodeWithTag("active_download_card").assertIsDisplayed()
        composeRule.onNodeWithText("Connecting on best available network…").assertIsDisplayed()

        composeRule.runOnUiThread {
            downloadsState = downloadsState.copy(
                activeDownload = activeWifiWaiting.copy(status = DownloadStatus.DOWNLOADING.name),
                transferTelemetry = mapOf(
                    10L to TransferTelemetry(
                        downloadId = 10L,
                        speedText = "3.4 MB/s",
                        etaText = "00:30",
                        networkLabel = "Wi-Fi"
                    )
                )
            )
        }
        composeRule.onNodeWithTag("active_network_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Wi-Fi").assertIsDisplayed()

        // Queued item renders cancel button and invokes onCancelQueuedItem
        composeRule.onNodeWithTag("queued_download_card_22").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_queued_button_22").assertIsDisplayed().performClick()
        assertEquals(22L, cancelledQueued?.id)

        // Scroll LazyColumn to saved item and verify 1-tap external player button
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("saved_item_card_33"))
        composeRule.onNodeWithTag("external_play_item_button_33").performScrollTo().assertIsDisplayed()

        // Open OfflineMediaPlayerSheet by setting playingItem
        composeRule.runOnUiThread {
            downloadsState = downloadsState.copy(playingItem = savedItemWithCustomFolder)
        }
        composeRule.waitForIdle()

        // Sheet displays savedFolderLabel, Close button, Open With & Share actions
        composeRule.onNodeWithText("Indie Artist · Music/CustomFolder · 6 MB").assertIsDisplayed()
        composeRule.onNodeWithTag("player_open_with_button").assertExists()
        composeRule.onNodeWithTag("player_share_button").assertExists()
        composeRule.onNodeWithTag("player_close_button").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close").assertIsDisplayed().performClick()
        assertTrue(closedPlayer)
    }

    @Test
    fun `settingsScreen renders version, engine and update messages, best network, background styles, player mode, and reset flow`() {
        var settingsState by mutableStateOf(
            SettingsUiState(
                engineStatusMessage = "Engine is up to date (2026.12.15)",
                engineUpdateIsError = false,
                appUpdateMessage = "SavePocket v${BuildConfig.VERSION_NAME} is up to date",
                appUpdateIsError = false,
                appVersionName = BuildConfig.VERSION_NAME
            )
        )
        var selectedBgStyle: BackgroundStyle? = null
        var selectedAccent: AccentPalette? = null
        var selectedButtonColor: ButtonColorStyle? = null
        var selectedCardStyle: CardStyle? = null
        var selectedPlayerMode: PreferredPlayerMode? = null
        var openResetClicked = false
        var confirmResetClicked = false

        composeRule.setContent {
            SavePocketTheme {
                SettingsScreen(
                    preferences = UserPreferences(),
                    settingsState = settingsState,
                    savedFileCount = 2,
                    savedStorageLabel = "120 MB",
                    bottomContentPadding = PaddingValues(0.dp),
                    nestedScrollConnection = noOpNestedScroll,
                    onSelectThemeMode = {},
                    onSelectAccentPalette = { selectedAccent = it },
                    onSelectBackgroundStyle = { selectedBgStyle = it },
                    onSelectButtonColorStyle = { selectedButtonColor = it },
                    onSelectCardStyle = { selectedCardStyle = it },
                    onSelectPreferredPlayerMode = { selectedPlayerMode = it },
                    onToggleWifiAutoUpdate = {},
                    onOpenFolderDialog = {},
                    onDismissFolderDialog = {},
                    onSelectFolder = { _, _ -> },
                    onFixOrUpdateEngine = {},
                    onCheckAppUpdate = {},
                    onOpenResetDialog = { openResetClicked = true },
                    onDismissResetDialog = {},
                    onConfirmResetAllSettings = { confirmResetClicked = true }
                )
            }
        }

        // Expanded accent colors, button colors, background styles, card styles, and player mode selectors
        composeRule.onNodeWithTag("accent_swatch_blue").performScrollTo().performClick()
        assertEquals(AccentPalette.ROYAL_BLUE, selectedAccent)

        composeRule.onNodeWithTag("btn_color_violet").performScrollTo().performClick()
        assertEquals(ButtonColorStyle.VIOLET, selectedButtonColor)

        composeRule.onNodeWithTag("bg_style_deep_ocean").performScrollTo().performClick()
        assertEquals(BackgroundStyle.DEEP_OCEAN, selectedBgStyle)

        composeRule.onNodeWithTag("card_style_outlined").performScrollTo().performClick()
        assertEquals(CardStyle.OUTLINED, selectedCardStyle)

        composeRule.onNodeWithTag("best_network_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Best Network (Prefers Wi-Fi)").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Wi-Fi Only Downloads", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("player_mode_external").performScrollTo().performClick()
        assertEquals(PreferredPlayerMode.EXTERNAL, selectedPlayerMode)

        // Engine status and app update status messages are displayed
        composeRule.onNodeWithTag("engine_ready_status")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Engine is up to date (2026.12.15)")

        // Clean BuildConfig.VERSION_NAME display without literal format placeholders or hardcoded v2.4.1
        composeRule.onNodeWithText("v${BuildConfig.VERSION_NAME}").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("%1\$s", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("v2.4.1", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithText("SavePocket v${BuildConfig.VERSION_NAME} is up to date")
            .performScrollTo()
            .assertIsDisplayed()

        // Reset All Settings button, confirmation dialog, and success message
        composeRule.onNodeWithTag("reset_all_settings_button").performScrollTo().performClick()
        assertTrue(openResetClicked)

        composeRule.runOnUiThread {
            settingsState = settingsState.copy(showResetConfirmDialog = true)
        }
        composeRule.onNodeWithTag("confirm_reset_settings_button").assertIsDisplayed().performClick()
        assertTrue(confirmResetClicked)

        composeRule.runOnUiThread {
            settingsState = settingsState.copy(
                showResetConfirmDialog = false,
                showResetSuccessMessage = true
            )
        }
        composeRule.onNodeWithTag("reset_success_message").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `freshStartSetupDialog allows choosing folder, theme, background style, and completing onboarding`() {
        var selectedFolder = "Movies/VideoSaver"
        var selectedTheme = ThemeMode.DARK
        var selectedBg = BackgroundStyle.DEFAULT
        var finished = false

        composeRule.setContent {
            SavePocketTheme(themeMode = selectedTheme, backgroundStyle = selectedBg) {
                FreshStartSetupDialog(
                    currentFolder = selectedFolder,
                    currentThemeMode = selectedTheme,
                    currentBackgroundStyle = selectedBg,
                    onSelectFolder = { folder, _ -> selectedFolder = folder },
                    onSelectThemeMode = { selectedTheme = it },
                    onSelectBackgroundStyle = { selectedBg = it },
                    onFinish = { finished = true }
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_title").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_folder_music").performScrollTo().performClick()
        assertEquals("Music/SavePocket", selectedFolder)

        composeRule.onNodeWithTag("onboarding_theme_light").performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithTag("onboarding_bg_amoled_black").performScrollTo().performClick()
        assertEquals(BackgroundStyle.AMOLED_BLACK, selectedBg)

        composeRule.onNodeWithTag("onboarding_continue_button").performClick()
        assertTrue(finished)
    }
}
