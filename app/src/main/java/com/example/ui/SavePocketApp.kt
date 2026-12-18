package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.PreferredPlayerMode
import com.example.ui.components.BootingLogoOverlay
import com.example.ui.components.FreshStartSetupDialog
import com.example.ui.components.InAppAuthSheet
import com.example.ui.components.SavePocketBottomDock
import com.example.ui.components.SavePocketNavigationRail
import com.example.ui.components.SavePocketTab
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FfmpegConfigScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SavePocketTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun SavePocketApp(
    viewModel: SavePocketViewModel,
    onRequestNotificationPermission: () -> Unit = {}
) {
    val themeAppearance by viewModel.themeAppearanceFlow.collectAsStateWithLifecycle()

    SavePocketTheme(
        themeMode = themeAppearance.themeMode,
        accentPalette = themeAppearance.accentPalette,
        backgroundStyle = themeAppearance.backgroundStyle,
        customAccentHex = themeAppearance.customAccentHex,
        buttonColorStyle = themeAppearance.buttonColorStyle,
        customButtonHex = themeAppearance.customButtonHex,
        customBackgroundHex = themeAppearance.customBackgroundHex,
        cardStyle = themeAppearance.cardStyle
    ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: SavePocketTab.HOME.route

        var isDockVisible by remember { mutableStateOf(true) }
        var scrollAccumulator by remember { mutableFloatStateOf(0f) }
        val density = LocalDensity.current
        val hideThresholdPx = with(density) { 18.dp.toPx() }
        val showThresholdPx = with(density) { 6.dp.toPx() }

        val dockNestedScrollConnection = remember(hideThresholdPx, showThresholdPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val deltaY = available.y
                    if (deltaY < -1f) {
                        scrollAccumulator = (scrollAccumulator + (-deltaY)).coerceAtLeast(0f)
                        if (scrollAccumulator > hideThresholdPx && isDockVisible) {
                            isDockVisible = false
                        }
                    } else if (deltaY > 1f) {
                        scrollAccumulator = 0f
                        if (deltaY > showThresholdPx || !isDockVisible) {
                            isDockVisible = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }

        val navigateToTab: (SavePocketTab) -> Unit = { tab ->
            isDockVisible = true
            scrollAccumulator = 0f
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        // Automatically read copied link from clipboard whenever the app window gains focus
        val windowInfo = LocalWindowInfo.current
        val clipboardManager = LocalClipboardManager.current
        LaunchedEffect(windowInfo.isWindowFocused) {
            if (windowInfo.isWindowFocused) {
                viewModel.onClipboardWindowFocusCheck(clipboardManager.getText()?.text)
            }
        }

        // Jump straight to Home whenever a link is shared into SavePocket from another app
        val shareNavToken by viewModel.shareNavTokenFlow.collectAsStateWithLifecycle()
        LaunchedEffect(shareNavToken) {
            if (shareNavToken > 0L) {
                navigateToTab(SavePocketTab.HOME)
            }
        }

        val configuration = LocalConfiguration.current
        val useNavigationRail = with(density) {
            configuration.screenWidthDp.dp >= 840.dp
        }
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val contentBottomPadding = if (useNavigationRail) {
            PaddingValues(bottom = navBarBottom + 16.dp)
        } else {
            PaddingValues(bottom = navBarBottom + 104.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    SavePocketNavigationRailHost(
                        currentRoute = currentRoute,
                        viewModel = viewModel,
                        onSelectTab = navigateToTab
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = SavePocketTab.HOME.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(SavePocketTab.HOME.route) {
                            val homeState by viewModel.homeUiFlow.collectAsStateWithLifecycle()
                            val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
                            HomeScreen(
                                homeState = homeState,
                                preferences = preferences,
                                bottomContentPadding = contentBottomPadding,
                                nestedScrollConnection = dockNestedScrollConnection,
                                onUrlChanged = viewModel::onUrlChanged,
                                onClearUrl = viewModel::onClearUrl,
                                onPasteLink = viewModel::onPasteLink,
                                onRetryPreviewFetch = viewModel::onRetryPreviewFetch,
                                onSelectFormat = viewModel::onSelectFormat,
                                onToggleMoreQualities = viewModel::onToggleMoreQualities,
                                onToggleFfmpegEnabled = viewModel::onToggleHomeFfmpegEnabled,
                                onUpdateFfmpegOptions = viewModel::onUpdateFfmpegOptions,
                                onOpenFfmpegWindow = viewModel::onOpenFfmpegWindowForNewDownload,
                                onOpenAdvancedSheet = viewModel::onOpenAdvancedSheet,
                                onCloseAdvancedSheet = viewModel::onCloseAdvancedSheet,
                                onUpdateYtDlpOptions = viewModel::onUpdateYtDlpOptions,
                                onResetYtDlpOptions = viewModel::onResetYtDlpOptions,
                                onToggleClipEnabled = viewModel::onToggleClipEnabled,
                                onClipStartChanged = viewModel::onClipStartChanged,
                                onClipEndChanged = viewModel::onClipEndChanged,
                                onPlaylistItemsRangeChanged = viewModel::onPlaylistItemsRangeChanged,
                                onDownloadNow = {
                                    onRequestNotificationPermission()
                                    viewModel.onDownloadNow()
                                },
                                onOpenDownloadsTab = { navigateToTab(SavePocketTab.DOWNLOADS) },
                                onOpenInAppAuth = { viewModel.onOpenInAppAuth() }
                            )
                        }

                        composable(SavePocketTab.DOWNLOADS.route) {
                            val downloadsState by viewModel.downloadsUiFlow.collectAsStateWithLifecycle()
                            val downloadPrefsFlow = remember(viewModel) {
                                viewModel.preferencesFlow
                                    .map { it.downloadFolder to it.preferredPlayerMode }
                                    .distinctUntilChanged()
                            }
                            val downloadPrefs by downloadPrefsFlow.collectAsStateWithLifecycle(
                                initialValue = "Movies/VideoSaver" to PreferredPlayerMode.INTERNAL
                            )
                            DownloadsScreen(
                                state = downloadsState,
                                downloadFolder = downloadPrefs.first,
                                preferredPlayerMode = downloadPrefs.second,
                                bottomContentPadding = contentBottomPadding,
                                nestedScrollConnection = dockNestedScrollConnection,
                                onToggleSearch = viewModel::onToggleSearch,
                                onSearchQueryChanged = viewModel::onSearchQueryChanged,
                                onToggleShowMoreQueue = viewModel::onToggleShowMoreQueue,
                                onSelectFilter = viewModel::onSelectFilter,
                                onTogglePauseResumeRetry = viewModel::onTogglePauseResumeRetry,
                                onCancelActiveDownload = viewModel::onCancelActiveDownload,
                                onPlayItem = viewModel::onPlayItem,
                                onConvertItem = viewModel::onOpenFfmpegWindowForExistingItem,
                                onClosePlayer = viewModel::onClosePlayer,
                                onDeleteSavedItem = viewModel::onDeleteSavedItem,
                                onUndoDelete = viewModel::onUndoDelete,
                                onDismissUndo = viewModel::onDismissUndoDelete,
                                onCancelQueuedItem = viewModel::onCancelQueuedItem,
                                onDismissUndoDelete = viewModel::onDismissUndoDelete
                            )
                        }

                        composable(SavePocketTab.SETTINGS.route) {
                            val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
                            val settingsState by viewModel.settingsUiFlow.collectAsStateWithLifecycle()
                            val savedSummaryFlow = remember(viewModel) {
                                viewModel.downloadsUiFlow
                                    .map { it.savedDownloads.size to it.totalSavedStorageLabel }
                                    .distinctUntilChanged()
                            }
                            val savedSummary by savedSummaryFlow.collectAsStateWithLifecycle(
                                initialValue = 0 to "0 MB"
                            )
                            SettingsScreen(
                                preferences = preferences,
                                settingsState = settingsState,
                                savedFileCount = savedSummary.first,
                                savedStorageLabel = savedSummary.second,
                                bottomContentPadding = contentBottomPadding,
                                nestedScrollConnection = dockNestedScrollConnection,
                                onSelectThemeMode = viewModel::onSelectThemeMode,
                                onSelectAccentPalette = viewModel::onSelectAccentPalette,
                                onSelectCustomAccentHex = viewModel::onSelectCustomAccentHex,
                                onSelectBackgroundStyle = viewModel::onSelectBackgroundStyle,
                                onSelectCustomBackgroundHex = viewModel::onSelectCustomBackgroundHex,
                                onSelectButtonColorStyle = viewModel::onSelectButtonColorStyle,
                                onSelectCustomButtonHex = viewModel::onSelectCustomButtonHex,
                                onSelectCardStyle = viewModel::onSelectCardStyle,
                                onSelectPreferredPlayerMode = viewModel::onSelectPreferredPlayerMode,
                                onToggleWifiAutoUpdate = viewModel::onToggleWifiAutoUpdate,
                                onOpenFolderDialog = viewModel::onOpenFolderDialog,
                                onDismissFolderDialog = viewModel::onDismissFolderDialog,
                                onSelectFolder = viewModel::onSelectFolder,
                                onFixOrUpdateEngine = viewModel::onFixOrUpdateEngine,
                                onCheckAppUpdate = viewModel::onCheckAppUpdate,
                                onOpenResetDialog = viewModel::onOpenResetDialog,
                                onDismissResetDialog = viewModel::onDismissResetDialog,
                                onConfirmResetAllSettings = viewModel::onConfirmResetAllSettings
                            )
                        }
                    }

                    if (!useNavigationRail) {
                        SavePocketBottomDockHost(
                            currentRoute = currentRoute,
                            visible = isDockVisible,
                            viewModel = viewModel,
                            onSelectTab = navigateToTab,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            FfmpegWindowOverlayHost(viewModel = viewModel)

            InAppAuthSheetHost(viewModel = viewModel)

            OnboardingDialogHost(viewModel = viewModel)

            BootSplashOverlayHost(viewModel = viewModel)
        }
    }
}

@Composable
private fun SavePocketNavigationRailHost(
    currentRoute: String,
    viewModel: SavePocketViewModel,
    onSelectTab: (SavePocketTab) -> Unit
) {
    val activeCount by viewModel.activeBadgeCountFlow.collectAsStateWithLifecycle()
    SavePocketNavigationRail(
        currentRoute = currentRoute,
        activeDownloadCount = activeCount,
        onSelectTab = onSelectTab
    )
}

@Composable
private fun SavePocketBottomDockHost(
    currentRoute: String,
    visible: Boolean,
    viewModel: SavePocketViewModel,
    onSelectTab: (SavePocketTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCount by viewModel.activeBadgeCountFlow.collectAsStateWithLifecycle()
    SavePocketBottomDock(
        currentRoute = currentRoute,
        visible = visible,
        activeDownloadCount = activeCount,
        onSelectTab = onSelectTab,
        modifier = modifier
    )
}

@Composable
private fun FfmpegWindowOverlayHost(viewModel: SavePocketViewModel) {
    val ffmpegWindow by viewModel.ffmpegWindowFlow.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = ffmpegWindow.isOpen,
        enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut()
    ) {
        val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
        FfmpegConfigScreen(
            options = preferences.ffmpeg,
            targetItem = ffmpegWindow.targetExistingItem,
            initialShowAdvanced = ffmpegWindow.initialShowAdvanced,
            onUpdateOptions = viewModel::onUpdateFfmpegOptions,
            onResetDefaults = viewModel::onResetFfmpegOptions,
            onApplyAndConfirm = viewModel::onApplyFfmpegWindow,
            onDismiss = viewModel::onCloseFfmpegWindow
        )
    }
}

@Composable
private fun InAppAuthSheetHost(viewModel: SavePocketViewModel) {
    val inAppAuthUrl by viewModel.inAppAuthUrlFlow.collectAsStateWithLifecycle()
    inAppAuthUrl?.let { targetUrl ->
        InAppAuthSheet(
            targetUrl = targetUrl,
            onCookiesCaptured = viewModel::onInAppAuthCompleted,
            onDismiss = viewModel::onDismissInAppAuth
        )
    }
}

@Composable
private fun OnboardingDialogHost(viewModel: SavePocketViewModel) {
    val showOnboarding by viewModel.shouldShowOnboardingFlow.collectAsStateWithLifecycle()
    if (showOnboarding) {
        val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
        FreshStartSetupDialog(
            currentFolder = preferences.downloadFolder,
            currentThemeMode = preferences.themeMode,
            currentBackgroundStyle = preferences.backgroundStyle,
            onSelectFolder = viewModel::onSelectFolder,
            onSelectThemeMode = viewModel::onSelectThemeMode,
            onSelectBackgroundStyle = viewModel::onSelectBackgroundStyle,
            onFinish = viewModel::onCompleteOnboarding,
            currentAccentPalette = preferences.accentPalette,
            onSelectAccentPalette = viewModel::onSelectAccentPalette
        )
    }
}

@Composable
private fun BootSplashOverlayHost(viewModel: SavePocketViewModel) {
    val bootSplashFinished by viewModel.bootSplashFinishedFlow.collectAsStateWithLifecycle()
    BootingLogoOverlay(
        visible = !bootSplashFinished,
        onBootFinished = viewModel::onBootSplashCompleted
    )
}
