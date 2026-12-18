package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.SavePocketApplication
import com.example.data.DownloadEntity
import com.example.data.DownloadFormat
import com.example.data.DownloadRepository
import com.example.data.DownloadStatus
import com.example.data.DownloadsFilter
import com.example.data.FfmpegOptions
import com.example.data.LinkNotice
import com.example.data.MediaCatalog
import com.example.data.MediaCategory
import com.example.data.MediaLinkParser
import com.example.data.MediaPreview
import com.example.data.PreferencesRepository
import com.example.data.PreferredPlayerMode
import com.example.data.PreviewUiState
import com.example.data.SavePocketDatabase
import com.example.data.UrlValidationState
import com.example.data.UserPreferences
import com.example.data.YtDlpOptions
import com.example.engine.AppUpdateResult
import com.example.engine.CookieSyncManager
import com.example.engine.DownloadOrchestrator
import com.example.engine.EngineInitializer
import com.example.engine.EngineUpdateResult
import com.example.engine.EngineUpdateWorker
import com.example.engine.MediaMetadataExtractor
import com.example.engine.TransferTelemetry
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ButtonColorStyle
import com.example.ui.theme.CardStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val urlInput: String = "",
    val urlValidation: UrlValidationState = UrlValidationState.Empty,
    val previewState: PreviewUiState = PreviewUiState.Idle,
    val selectedFormat: DownloadFormat = DownloadFormat.HD_1080P,
    val moreQualitiesExpanded: Boolean = false,
    val isAdvancedSheetOpen: Boolean = false,
    val clipEnabled: Boolean = false,
    val clipStart: String = "00:00",
    val clipEnd: String = "",
    val playlistItemsRange: String = "",
    val isStartingDownload: Boolean = false,
    val showSavingBanner: Boolean = false,
    val savingBannerUsesFfmpeg: Boolean = false,
    val linkNotice: LinkNotice = LinkNotice.NONE
)

data class FfmpegWindowUiState(
    val isOpen: Boolean = false,
    val targetExistingItem: DownloadEntity? = null,
    val initialShowAdvanced: Boolean = false
)

data class DownloadsUiState(
    val activeDownload: DownloadEntity? = null,
    val queuedDownloads: List<DownloadEntity> = emptyList(),
    val savedDownloads: List<DownloadEntity> = emptyList(),
    val filteredSavedDownloads: List<DownloadEntity> = emptyList(),
    val totalSavedStorageLabel: String = "0 MB",
    val transferTelemetry: Map<Long, TransferTelemetry> = emptyMap(),
    val selectedFilter: DownloadsFilter = DownloadsFilter.ALL,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val showMoreQueue: Boolean = false,
    val playingItem: DownloadEntity? = null,
    val recentlyDeletedItem: DownloadEntity? = null
) {
    val activeAndQueuedCount: Int
        get() = (if (activeDownload != null) 1 else 0) + queuedDownloads.size
}

data class ThemeAppearance(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.CORAL,
    val customAccentHex: Long = 0xFFFFB5A0L,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.DEFAULT,
    val customBackgroundHex: Long = 0xFF1A2538L,
    val buttonColorStyle: ButtonColorStyle = ButtonColorStyle.MATCH_ACCENT,
    val customButtonHex: Long = 0xFF8AB4FFL,
    val cardStyle: CardStyle = CardStyle.DEFAULT
)

data class SettingsUiState(
    val isCheckingEngine: Boolean = false,
    val showEngineReadyMessage: Boolean = false,
    val engineStatusMessage: String? = null,
    val engineUpdateIsError: Boolean = false,
    val showAppUpToDateMessage: Boolean = false,
    val appUpdateMessage: String? = null,
    val appUpdateIsError: Boolean = false,
    val isCheckingAppUpdate: Boolean = false,
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val showFolderDialog: Boolean = false,
    val showResetConfirmDialog: Boolean = false,
    val showResetSuccessMessage: Boolean = false
)

data class SavePocketUiState(
    val hasFinishedBootSplash: Boolean = false,
    val pendingOpenHomeFromShare: Long = 0L,
    val preferences: UserPreferences = UserPreferences(),
    val home: HomeUiState = HomeUiState(),
    val ffmpegWindow: FfmpegWindowUiState = FfmpegWindowUiState(),
    val downloads: DownloadsUiState = DownloadsUiState(),
    val settings: SettingsUiState = SettingsUiState()
)

class SavePocketViewModel(
    private val application: Application,
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val metadataExtractor: MediaMetadataExtractor,
    private val downloadOrchestrator: DownloadOrchestrator,
    private val cookieSyncManager: CookieSyncManager
) : ViewModel() {

    private val bootAndNavState = MutableStateFlow(BootAndNavControls())
    private val homeState = MutableStateFlow(HomeUiState())
    private val ffmpegWindowState = MutableStateFlow(FfmpegWindowUiState())
    private val downloadsUiControls = MutableStateFlow(DownloadsControls())
    private val settingsState = MutableStateFlow(SettingsUiState())
    private val pendingDeleteIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _inAppAuthUrlFlow = MutableStateFlow<String?>(null)

    private var lastProcessedClipboardUrl: String? = null
    private var previewFetchJob: Job? = null
    private var savingBannerJob: Job? = null
    private var linkNoticeJob: Job? = null
    private var engineStatusJob: Job? = null
    private var appUpdateJob: Job? = null
    private var pendingDeleteJob: Job? = null
    private var resetSuccessJob: Job? = null

    val preferencesFlow: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    val themeAppearanceFlow: StateFlow<ThemeAppearance> = preferencesFlow
        .map {
            ThemeAppearance(
                themeMode = it.themeMode,
                accentPalette = it.accentPalette,
                customAccentHex = it.customAccentHex,
                backgroundStyle = it.backgroundStyle,
                customBackgroundHex = it.customBackgroundHex,
                buttonColorStyle = it.buttonColorStyle,
                customButtonHex = it.customButtonHex,
                cardStyle = it.cardStyle
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeAppearance()
        )

    val themePreferencesFlow: StateFlow<Pair<ThemeMode, AccentPalette>> = preferencesFlow
        .map { it.themeMode to it.accentPalette }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeMode.DARK to AccentPalette.CORAL
        )

    val bootSplashFinishedFlow: StateFlow<Boolean> = bootAndNavState
        .map { it.hasFinishedBootSplash }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val shouldShowOnboardingFlow: StateFlow<Boolean> = combine(
        bootSplashFinishedFlow,
        preferencesRepository.preferencesFlow
    ) { bootFinished, prefs ->
        bootFinished && !prefs.hasCompletedOnboarding
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val shareNavTokenFlow: StateFlow<Long> = bootAndNavState
        .map { it.shareEventToken }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0L
        )

    val inAppAuthUrlFlow: StateFlow<String?> = _inAppAuthUrlFlow.asStateFlow()

    val homeUiFlow: StateFlow<HomeUiState> = homeState.asStateFlow()

    val ffmpegWindowFlow: StateFlow<FfmpegWindowUiState> = ffmpegWindowState.asStateFlow()

    val downloadsUiFlow: StateFlow<DownloadsUiState> = combine(
        downloadRepository.downloadsFlow,
        pendingDeleteIds,
        downloadsUiControls,
        downloadOrchestrator.telemetry
    ) { allDownloads, hiddenDeleteIds, controls, telemetryMap ->
        val active = allDownloads.firstOrNull { it.downloadStatus.isActiveSlotItem }
        val queued = allDownloads.filter { it.downloadStatus == DownloadStatus.QUEUED }
        val saved = allDownloads.filter {
            it.downloadStatus == DownloadStatus.SAVED && it.id !in hiddenDeleteIds
        }
        DownloadsUiState(
            activeDownload = active,
            queuedDownloads = queued,
            savedDownloads = saved,
            filteredSavedDownloads = computeFilteredSavedDownloads(
                saved = saved,
                filter = controls.filter,
                searchQuery = controls.searchQuery
            ),
            totalSavedStorageLabel = computeTotalSavedStorageLabel(saved),
            transferTelemetry = telemetryMap,
            selectedFilter = controls.filter,
            isSearchOpen = controls.isSearchOpen,
            searchQuery = controls.searchQuery,
            showMoreQueue = controls.showMoreQueue,
            playingItem = controls.playingItem,
            recentlyDeletedItem = controls.recentlyDeletedItem
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadsUiState()
    )

    val activeBadgeCountFlow: StateFlow<Int> = downloadsUiFlow
        .map { it.activeAndQueuedCount }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val settingsUiFlow: StateFlow<SettingsUiState> = settingsState.asStateFlow()

    val uiState: StateFlow<SavePocketUiState> = combine(
        combine(bootAndNavState, ffmpegWindowState) { bootNav, ffmpegWin -> bootNav to ffmpegWin },
        preferencesFlow,
        homeUiFlow,
        downloadsUiFlow,
        settingsUiFlow
    ) { (bootNav, ffmpegWin), prefs, home, downloads, settings ->
        SavePocketUiState(
            hasFinishedBootSplash = bootNav.hasFinishedBootSplash,
            pendingOpenHomeFromShare = bootNav.shareEventToken,
            preferences = prefs,
            home = home,
            ffmpegWindow = ffmpegWin,
            downloads = downloads,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SavePocketUiState()
    )

    fun onBootSplashCompleted() {
        bootAndNavState.update { it.copy(hasFinishedBootSplash = true) }
    }

    private fun resolvePreview(
        rawInput: String,
        debounceMs: Long,
        forceUseCookies: Boolean = false
    ) {
        previewFetchJob?.cancel()
        val validation = MediaLinkParser.validate(rawInput)
        if (validation !is UrlValidationState.Valid) {
            homeState.update {
                it.copy(
                    urlValidation = validation,
                    previewState = PreviewUiState.Idle
                )
            }
            return
        }

        val normalizedUrl = validation.normalizedUrl
        val useCookies = forceUseCookies || preferencesFlow.value.ytDlp.useBrowserCookies
        previewFetchJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            metadataExtractor.extractPreviewFlow(
                rawInput = normalizedUrl,
                useBrowserCookies = useCookies
            ).collect { emitted ->
                if (homeState.value.urlInput.trim() == rawInput.trim() ||
                    MediaLinkParser.extractUrl(homeState.value.urlInput) == normalizedUrl
                ) {
                    homeState.update { it.copy(previewState = emitted) }
                }
            }
        }
    }

    // Automatic clipboard check when window gains focus — only when URL field is blank
    fun onClipboardWindowFocusCheck(clipboardText: String?) {
        if (homeState.value.urlInput.isNotBlank()) return
        val extracted = MediaLinkParser.extractUrl(clipboardText) ?: return
        if (extracted == lastProcessedClipboardUrl) return

        lastProcessedClipboardUrl = extracted
        val validation = MediaLinkParser.validate(extracted)
        homeState.update {
            it.copy(
                urlInput = extracted,
                urlValidation = validation,
                linkNotice = LinkNotice.CLIPBOARD_AUTO_PASTED
            )
        }
        resolvePreview(extracted, debounceMs = 0L)
        scheduleClearLinkNotice()
    }

    // Incoming Android Share sheet link (ACTION_SEND)
    fun onSharedTextReceived(sharedText: String?) {
        val extracted = MediaLinkParser.extractUrl(sharedText) ?: return
        lastProcessedClipboardUrl = extracted
        val validation = MediaLinkParser.validate(extracted)
        bootAndNavState.update {
            it.copy(
                hasFinishedBootSplash = true,
                shareEventToken = System.currentTimeMillis()
            )
        }
        homeState.update {
            it.copy(
                urlInput = extracted,
                urlValidation = validation,
                linkNotice = LinkNotice.SHARED_FROM_APP
            )
        }
        resolvePreview(extracted, debounceMs = 0L)
        scheduleClearLinkNotice()
    }

    fun onShareIncomingUrl(sharedText: String?) = onSharedTextReceived(sharedText)

    // Home Actions
    fun onUrlChanged(newUrl: String) {
        val validation = MediaLinkParser.validate(newUrl)
        homeState.update {
            it.copy(
                urlInput = newUrl,
                urlValidation = validation,
                previewState = if (validation is UrlValidationState.Valid) {
                    it.previewState
                } else {
                    PreviewUiState.Idle
                },
                linkNotice = LinkNotice.NONE
            )
        }
        resolvePreview(newUrl, debounceMs = 350L)
    }

    fun onClearUrl() {
        previewFetchJob?.cancel()
        val current = homeState.value.urlInput.trim()
        if (current.isNotEmpty()) {
            lastProcessedClipboardUrl = current
        }
        homeState.update {
            it.copy(
                urlInput = "",
                urlValidation = UrlValidationState.Empty,
                previewState = PreviewUiState.Idle,
                clipEnabled = false,
                clipStart = "00:00",
                clipEnd = "",
                playlistItemsRange = "",
                linkNotice = LinkNotice.NONE
            )
        }
    }

    fun onPasteLink(clipboardText: String?) {
        val extracted = MediaLinkParser.extractUrl(clipboardText)
        if (extracted != null) {
            lastProcessedClipboardUrl = extracted
            val validation = MediaLinkParser.validate(extracted)
            homeState.update {
                it.copy(
                    urlInput = extracted,
                    urlValidation = validation,
                    linkNotice = LinkNotice.CLIPBOARD_AUTO_PASTED
                )
            }
            resolvePreview(extracted, debounceMs = 0L)
        } else {
            homeState.update {
                it.copy(linkNotice = LinkNotice.CLIPBOARD_EMPTY)
            }
        }
        scheduleClearLinkNotice()
    }

    fun onRetryPreviewFetch() {
        resolvePreview(homeState.value.urlInput, debounceMs = 0L)
    }

    private fun scheduleClearLinkNotice() {
        linkNoticeJob?.cancel()
        linkNoticeJob = viewModelScope.launch {
            delay(3_200L)
            homeState.update { it.copy(linkNotice = LinkNotice.NONE) }
        }
    }

    fun onSelectFormat(format: DownloadFormat) {
        homeState.update { it.copy(selectedFormat = format) }
    }

    fun onToggleMoreQualities() {
        homeState.update { it.copy(moreQualitiesExpanded = !it.moreQualitiesExpanded) }
    }

    // FFmpeg Simple & Separate Configuration Window Actions
    fun onToggleHomeFfmpegEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateFfmpegOptions { it.copy(enabled = enabled) }
        }
    }

    fun onOpenFfmpegWindowForNewDownload(openAdvanced: Boolean = false) {
        ffmpegWindowState.value = FfmpegWindowUiState(
            isOpen = true,
            targetExistingItem = null,
            initialShowAdvanced = openAdvanced
        )
    }

    fun onOpenFfmpegWindowForExistingItem(item: DownloadEntity) {
        ffmpegWindowState.value = FfmpegWindowUiState(
            isOpen = true,
            targetExistingItem = item,
            initialShowAdvanced = false
        )
    }

    fun onCloseFfmpegWindow() {
        ffmpegWindowState.update { it.copy(isOpen = false, targetExistingItem = null) }
    }

    fun onUpdateFfmpegOptions(transform: (FfmpegOptions) -> FfmpegOptions) {
        viewModelScope.launch {
            preferencesRepository.updateFfmpegOptions(transform)
        }
    }

    fun onResetFfmpegOptions() {
        viewModelScope.launch {
            preferencesRepository.resetFfmpegOptions(keepEnabled = true)
        }
    }

    fun onApplyFfmpegWindow() {
        val window = ffmpegWindowState.value
        val existing = window.targetExistingItem
        val ffmpeg = preferencesFlow.value.ffmpeg.coerced()

        if (existing == null) {
            viewModelScope.launch {
                preferencesRepository.updateFfmpegOptions { it.coerced().copy(enabled = true) }
            }
            onCloseFfmpegWindow()
            return
        }

        viewModelScope.launch {
            downloadOrchestrator.enqueueConversionForExistingItem(
                existing = existing,
                ffmpegOptions = ffmpeg.copy(enabled = true)
            )
        }
        onCloseFfmpegWindow()
    }

    // yt-dlp Advanced Options Sheet Actions
    fun onOpenAdvancedSheet() {
        homeState.update { it.copy(isAdvancedSheetOpen = true) }
    }

    fun onCloseAdvancedSheet() {
        homeState.update { it.copy(isAdvancedSheetOpen = false) }
    }

    fun onUpdateYtDlpOptions(transform: (YtDlpOptions) -> YtDlpOptions) {
        viewModelScope.launch {
            preferencesRepository.updateYtDlpOptions(transform)
        }
    }

    fun onResetYtDlpOptions() {
        viewModelScope.launch {
            preferencesRepository.resetYtDlpOptions()
        }
        homeState.update {
            it.copy(
                clipEnabled = false,
                clipStart = "00:00",
                clipEnd = "",
                playlistItemsRange = ""
            )
        }
    }

    fun onToggleClipEnabled(enabled: Boolean) {
        homeState.update { it.copy(clipEnabled = enabled) }
    }

    fun onClipStartChanged(start: String) {
        homeState.update { it.copy(clipStart = start) }
    }

    fun onClipEndChanged(end: String) {
        homeState.update { it.copy(clipEnd = end) }
    }

    fun onPlaylistItemsRangeChanged(range: String) {
        homeState.update { it.copy(playlistItemsRange = range) }
    }

    // In-App Browser Authentication Sheet Actions
    fun onOpenInAppAuth(targetUrl: String? = null) {
        val candidate = targetUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: (homeState.value.urlValidation as? UrlValidationState.Valid)?.normalizedUrl
            ?: homeState.value.urlInput.trim().takeIf {
                it.startsWith("http://", ignoreCase = true) ||
                    it.startsWith("https://", ignoreCase = true)
            }
            ?: "https://www.youtube.com"
        _inAppAuthUrlFlow.value = candidate
    }

    fun onInAppAuthCompleted(capturedUrl: String) {
        _inAppAuthUrlFlow.value = null
        viewModelScope.launch {
            val synced = cookieSyncManager.syncFromWebView(capturedUrl)
            if (synced && !preferencesFlow.value.ytDlp.useBrowserCookies) {
                preferencesRepository.updateYtDlpOptions { it.copy(useBrowserCookies = true) }
            }
            val currentUrl = homeState.value.urlInput
            if (currentUrl.isNotBlank()) {
                resolvePreview(
                    rawInput = currentUrl,
                    debounceMs = 0L,
                    forceUseCookies = synced || preferencesFlow.value.ytDlp.useBrowserCookies
                )
            }
        }
    }

    fun onDismissInAppAuth() {
        _inAppAuthUrlFlow.value = null
    }

    fun onDownloadNow() {
        val home = homeState.value
        if (home.isStartingDownload) return

        val preview = when (val pState = home.previewState) {
            is PreviewUiState.Success -> pState.preview
            else -> {
                val valid = home.urlValidation as? UrlValidationState.Valid
                    ?: (MediaLinkParser.validate(home.urlInput) as? UrlValidationState.Valid)
                    ?: return
                val parsed = MediaLinkParser.parse(valid.normalizedUrl)
                MediaPreview(
                    url = valid.normalizedUrl,
                    title = if (valid.isPlaylist) {
                        "${valid.platformLabel} Playlist"
                    } else {
                        "${valid.platformLabel} Media"
                    },
                    channel = valid.platformLabel,
                    duration = valid.platformLabel,
                    thumbnailUrl = parsed?.videoId?.let {
                        "https://i.ytimg.com/vi/$it/hqdefault.jpg"
                    }.orEmpty(),
                    platform = valid.platformLabel,
                    isPlaylist = valid.isPlaylist
                )
            }
        }

        val prefs = preferencesFlow.value
        val format = home.selectedFormat
        val ffmpeg = prefs.ffmpeg

        homeState.update { it.copy(isStartingDownload = true) }
        viewModelScope.launch {
            try {
                downloadOrchestrator.enqueueNewDownload(
                    preview = preview,
                    selectedFormat = format,
                    ytDlpOptions = prefs.ytDlp,
                    ffmpegOptions = ffmpeg,
                    clipEnabled = home.clipEnabled,
                    clipStart = home.clipStart,
                    clipEnd = home.clipEnd,
                    playlistItemsRange = home.playlistItemsRange
                )
                homeState.update {
                    it.copy(
                        isStartingDownload = false,
                        showSavingBanner = true,
                        savingBannerUsesFfmpeg = ffmpeg.enabled
                    )
                }
                savingBannerJob?.cancel()
                savingBannerJob = viewModelScope.launch {
                    delay(3_200L)
                    homeState.update { it.copy(showSavingBanner = false) }
                }
            } catch (_: Throwable) {
                homeState.update { it.copy(isStartingDownload = false) }
            }
        }
    }

    // Downloads Actions
    fun onToggleSearch() {
        downloadsUiControls.update {
            val nextOpen = !it.isSearchOpen
            it.copy(
                isSearchOpen = nextOpen,
                searchQuery = if (nextOpen) it.searchQuery else ""
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        downloadsUiControls.update { it.copy(searchQuery = query) }
    }

    fun onToggleShowMoreQueue() {
        downloadsUiControls.update { it.copy(showMoreQueue = !it.showMoreQueue) }
    }

    fun onSelectFilter(filter: DownloadsFilter) {
        downloadsUiControls.update { it.copy(filter = filter) }
    }

    fun onPauseOrResumeActive(item: DownloadEntity) {
        viewModelScope.launch {
            when (item.downloadStatus) {
                DownloadStatus.DOWNLOADING,
                DownloadStatus.REMUXING,
                DownloadStatus.TRANSCODING,
                DownloadStatus.WAITING_FOR_WIFI -> downloadOrchestrator.pauseItem(item)
                DownloadStatus.PAUSED,
                DownloadStatus.FAILED -> downloadOrchestrator.resumeOrRetryItem(item)
                else -> Unit
            }
        }
    }

    fun onTogglePauseResumeRetry(item: DownloadEntity) = onPauseOrResumeActive(item)

    fun onCancelActiveDownload(item: DownloadEntity) {
        viewModelScope.launch {
            downloadOrchestrator.cancelItem(item)
        }
    }

    fun onCancelQueuedItem(item: DownloadEntity) {
        viewModelScope.launch {
            downloadOrchestrator.cancelQueuedItem(item)
        }
    }

    fun onDeleteSavedItem(item: DownloadEntity) {
        val previousPending = downloadsUiControls.value.recentlyDeletedItem
        pendingDeleteJob?.cancel()

        if (previousPending != null && previousPending.id != item.id) {
            viewModelScope.launch {
                commitPendingDelete(previousPending)
            }
        }

        pendingDeleteIds.update { it + item.id }
        downloadsUiControls.update { controls ->
            controls.copy(
                playingItem = if (controls.playingItem?.id == item.id) null else controls.playingItem,
                recentlyDeletedItem = item
            )
        }
        pendingDeleteJob = viewModelScope.launch {
            delay(UNDO_DELETE_TIMEOUT_MS)
            commitPendingDelete(item)
        }
    }

    fun onUndoDelete() {
        pendingDeleteJob?.cancel()
        val item = downloadsUiControls.value.recentlyDeletedItem ?: return
        pendingDeleteIds.update { it - item.id }
        downloadsUiControls.update { it.copy(recentlyDeletedItem = null) }
    }

    fun onDismissUndoDelete() {
        pendingDeleteJob?.cancel()
        val item = downloadsUiControls.value.recentlyDeletedItem ?: return
        downloadsUiControls.update { it.copy(recentlyDeletedItem = null) }
        viewModelScope.launch {
            commitPendingDelete(item)
        }
    }

    fun onDismissUndo() = onDismissUndoDelete()

    private suspend fun commitPendingDelete(item: DownloadEntity) {
        downloadsUiControls.update { controls ->
            if (controls.recentlyDeletedItem?.id == item.id) {
                controls.copy(recentlyDeletedItem = null)
            } else {
                controls
            }
        }
        runCatching { downloadOrchestrator.deleteSavedItem(item) }
        pendingDeleteIds.update { it - item.id }
    }

    fun onPlayItem(item: DownloadEntity) {
        downloadsUiControls.update { it.copy(playingItem = item) }
    }

    fun onClosePlayer() {
        downloadsUiControls.update { it.copy(playingItem = null) }
    }

    // Settings Actions
    fun onSelectThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun onSelectAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { preferencesRepository.setAccentPalette(palette) }
    }

    fun onSelectCustomAccentHex(argbHex: Long) {
        viewModelScope.launch { preferencesRepository.setCustomAccentHex(argbHex) }
    }

    fun onSelectBackgroundStyle(style: BackgroundStyle) {
        viewModelScope.launch { preferencesRepository.setBackgroundStyle(style) }
    }

    fun onSelectCustomBackgroundHex(argbHex: Long) {
        viewModelScope.launch { preferencesRepository.setCustomBackgroundHex(argbHex) }
    }

    fun onSelectButtonColorStyle(style: ButtonColorStyle) {
        viewModelScope.launch { preferencesRepository.setButtonColorStyle(style) }
    }

    fun onSelectCustomButtonHex(argbHex: Long) {
        viewModelScope.launch { preferencesRepository.setCustomButtonHex(argbHex) }
    }

    fun onSelectCardStyle(style: CardStyle) {
        viewModelScope.launch { preferencesRepository.setCardStyle(style) }
    }

    fun onSelectPreferredPlayerMode(mode: PreferredPlayerMode) {
        viewModelScope.launch { preferencesRepository.setPreferredPlayerMode(mode) }
    }

    fun onCompleteOnboarding() {
        viewModelScope.launch { preferencesRepository.setHasCompletedOnboarding(true) }
    }

    fun onOpenResetDialog() {
        settingsState.update { it.copy(showResetConfirmDialog = true) }
    }

    fun onDismissResetDialog() {
        settingsState.update { it.copy(showResetConfirmDialog = false) }
    }

    fun onConfirmResetAllSettings() {
        resetSuccessJob?.cancel()
        viewModelScope.launch {
            preferencesRepository.resetAllSettings()
            EngineUpdateWorker.syncSchedule(application, true)
            settingsState.update {
                it.copy(
                    showResetConfirmDialog = false,
                    showResetSuccessMessage = true
                )
            }
            resetSuccessJob = viewModelScope.launch {
                delay(3_500L)
                settingsState.update { it.copy(showResetSuccessMessage = false) }
            }
        }
    }

    fun onToggleWifiAutoUpdate(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWifiAutoUpdate(enabled)
            EngineUpdateWorker.syncSchedule(application, enabled)
        }
    }

    fun onOpenFolderDialog() {
        settingsState.update { it.copy(showFolderDialog = true) }
    }

    fun onDismissFolderDialog() {
        settingsState.update { it.copy(showFolderDialog = false) }
    }

    fun onSelectFolder(displayLabel: String, treeUriString: String? = null) {
        viewModelScope.launch {
            preferencesRepository.setDownloadFolder(displayLabel, treeUriString)
            settingsState.update { it.copy(showFolderDialog = false) }
        }
    }

    fun onFixOrUpdateEngine() {
        engineStatusJob?.cancel()
        engineStatusJob = viewModelScope.launch {
            settingsState.update {
                it.copy(
                    isCheckingEngine = true,
                    showEngineReadyMessage = false,
                    engineStatusMessage = null,
                    engineUpdateIsError = false
                )
            }
            when (val result = EngineInitializer.updateEngine(application)) {
                is EngineUpdateResult.Updated -> {
                    preferencesRepository.setEngineLastUpdated(result.dateLabel)
                    val suffix = result.version?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    settingsState.update {
                        it.copy(
                            isCheckingEngine = false,
                            showEngineReadyMessage = true,
                            engineStatusMessage = "Engine updated$suffix",
                            engineUpdateIsError = false
                        )
                    }
                }
                is EngineUpdateResult.AlreadyUpToDate -> {
                    preferencesRepository.setEngineLastUpdated(result.dateLabel)
                    val suffix = result.version?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    settingsState.update {
                        it.copy(
                            isCheckingEngine = false,
                            showEngineReadyMessage = true,
                            engineStatusMessage = "Engine is up to date$suffix",
                            engineUpdateIsError = false
                        )
                    }
                }
                is EngineUpdateResult.Error -> {
                    settingsState.update {
                        it.copy(
                            isCheckingEngine = false,
                            showEngineReadyMessage = true,
                            engineStatusMessage = result.message,
                            engineUpdateIsError = true
                        )
                    }
                }
            }
            delay(4_000L)
            settingsState.update {
                it.copy(
                    showEngineReadyMessage = false,
                    engineStatusMessage = null
                )
            }
        }
    }

    fun onCheckAppUpdate() {
        appUpdateJob?.cancel()
        appUpdateJob = viewModelScope.launch {
            settingsState.update {
                it.copy(
                    isCheckingAppUpdate = true,
                    showAppUpToDateMessage = false,
                    appUpdateMessage = null,
                    appUpdateIsError = false
                )
            }
            when (
                val result = EngineInitializer.checkAppUpdate(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    context = application
                )
            ) {
                is AppUpdateResult.UpToDate -> {
                    settingsState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            showAppUpToDateMessage = true,
                            appUpdateMessage = "SavePocket v${result.currentVersion} is up to date",
                            appUpdateIsError = false
                        )
                    }
                }
                is AppUpdateResult.UpdateAvailable -> {
                    settingsState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            showAppUpToDateMessage = true,
                            appUpdateMessage = "Update available: v${result.latestVersion}",
                            appUpdateIsError = false
                        )
                    }
                }
                is AppUpdateResult.OfflineOrError -> {
                    settingsState.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            showAppUpToDateMessage = true,
                            appUpdateMessage = result.message,
                            appUpdateIsError = true
                        )
                    }
                }
            }
            delay(4_000L)
            settingsState.update {
                it.copy(
                    showAppUpToDateMessage = false,
                    appUpdateMessage = null
                )
            }
        }
    }

    private fun computeFilteredSavedDownloads(
        saved: List<DownloadEntity>,
        filter: DownloadsFilter,
        searchQuery: String
    ): List<DownloadEntity> {
        val byCategory = when (filter) {
            DownloadsFilter.ALL -> saved
            DownloadsFilter.VIDEO -> saved.filter { it.mediaCategory == MediaCategory.VIDEO }
            DownloadsFilter.AUDIO -> saved.filter { it.mediaCategory == MediaCategory.AUDIO }
        }
        val query = searchQuery.trim()
        if (query.isEmpty()) return byCategory
        return byCategory.filter { item ->
            item.title.contains(query, ignoreCase = true) ||
                item.channel.contains(query, ignoreCase = true) ||
                item.formatLabel.contains(query, ignoreCase = true)
        }
    }

    private fun computeTotalSavedStorageLabel(saved: List<DownloadEntity>): String {
        val totalMb = saved.sumOf { item ->
            if (item.actualSizeBytes > 0L) {
                item.actualSizeBytes / (1024.0 * 1024.0)
            } else {
                MediaCatalog.parseSizeMb(item.sizeLabel)
            }
        }
        return MediaCatalog.formatStorageMb(totalMb)
    }

    private data class BootAndNavControls(
        val hasFinishedBootSplash: Boolean = false,
        val shareEventToken: Long = 0L
    )

    private data class DownloadsControls(
        val filter: DownloadsFilter = DownloadsFilter.ALL,
        val isSearchOpen: Boolean = false,
        val searchQuery: String = "",
        val showMoreQueue: Boolean = false,
        val playingItem: DownloadEntity? = null,
        val recentlyDeletedItem: DownloadEntity? = null
    )

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            val savePocketApp = appContext as? SavePocketApplication
            if (savePocketApp != null) {
                return SavePocketViewModel(
                    application = savePocketApp,
                    downloadRepository = savePocketApp.downloadRepository,
                    preferencesRepository = savePocketApp.preferencesRepository,
                    metadataExtractor = savePocketApp.metadataExtractor,
                    downloadOrchestrator = savePocketApp.downloadOrchestrator,
                    cookieSyncManager = savePocketApp.cookieSyncManager
                ) as T
            }

            val application = appContext as Application
            val db = SavePocketDatabase.getInstance(application)
            val downloadRepo = DownloadRepository(db.downloadDao())
            val prefsRepo = PreferencesRepository(application)
            val cookieSync = CookieSyncManager(application, prefsRepo)
            val extractor = MediaMetadataExtractor(application, cookieSync)
            val orchestrator = DownloadOrchestrator.getInstance(application)
            return SavePocketViewModel(
                application = application,
                downloadRepository = downloadRepo,
                preferencesRepository = prefsRepo,
                metadataExtractor = extractor,
                downloadOrchestrator = orchestrator,
                cookieSyncManager = cookieSync
            ) as T
        }
    }

    companion object {
        private const val UNDO_DELETE_TIMEOUT_MS = 3_500L
    }
}
