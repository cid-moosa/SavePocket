package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ButtonColorStyle
import com.example.ui.theme.CardStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "savepocket_preferences")

enum class PreferredPlayerMode(val label: String) {
    INTERNAL("In-App Player"),
    EXTERNAL("External Player")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.CORAL,
    val customAccentHex: Long = 0xFFFFB5A0L,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.DEFAULT,
    val customBackgroundHex: Long = 0xFF1A2538L,
    val buttonColorStyle: ButtonColorStyle = ButtonColorStyle.MATCH_ACCENT,
    val customButtonHex: Long = 0xFF8AB4FFL,
    val cardStyle: CardStyle = CardStyle.DEFAULT,
    val preferredPlayerMode: PreferredPlayerMode = PreferredPlayerMode.INTERNAL,
    val hasCompletedOnboarding: Boolean = false,
    val downloadFolder: String = "Movies/VideoSaver",
    val downloadFolderUri: String? = null,
    val wifiAutoUpdate: Boolean = true,
    val engineLastUpdated: String = "Dec 11, 2026",
    val cookiesLastSyncedAt: Long? = null,
    val ytDlp: YtDlpOptions = YtDlpOptions(),
    val ffmpeg: FfmpegOptions = FfmpegOptions()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val CUSTOM_ACCENT_HEX = longPreferencesKey("custom_accent_hex")
        val BACKGROUND_STYLE = stringPreferencesKey("background_style")
        val CUSTOM_BACKGROUND_HEX = longPreferencesKey("custom_background_hex")
        val BUTTON_COLOR_STYLE = stringPreferencesKey("button_color_style")
        val CUSTOM_BUTTON_HEX = longPreferencesKey("custom_button_hex")
        val CARD_STYLE = stringPreferencesKey("card_style")
        val PREFERRED_PLAYER_MODE = stringPreferencesKey("preferred_player_mode")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder")
        val DOWNLOAD_FOLDER_URI = stringPreferencesKey("download_folder_uri")
        val WIFI_AUTO_UPDATE = booleanPreferencesKey("wifi_auto_update")
        val ENGINE_LAST_UPDATED = stringPreferencesKey("engine_last_updated")
        val COOKIES_LAST_SYNCED_AT = longPreferencesKey("cookies_last_synced_at")

        // yt-dlp Advanced Options
        val VIDEO_CONTAINER = stringPreferencesKey("ytdlp_video_container")
        val VIDEO_CODEC = stringPreferencesKey("ytdlp_video_codec")
        val AUDIO_FORMAT = stringPreferencesKey("ytdlp_audio_format")
        val AUDIO_BITRATE = stringPreferencesKey("ytdlp_audio_bitrate")
        val REMUX_ONLY = booleanPreferencesKey("ytdlp_remux_only")
        val INCLUDE_SUBTITLES = booleanPreferencesKey("include_subtitles")
        val AUTO_GENERATED_SUBS = booleanPreferencesKey("ytdlp_auto_subs")
        val EMBED_SUBTITLES = booleanPreferencesKey("ytdlp_embed_subs")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("ytdlp_sub_lang")
        val SUBTITLE_FORMAT = stringPreferencesKey("ytdlp_sub_format")
        val SAVE_COVER_PICTURE = booleanPreferencesKey("save_cover_picture")
        val EMBED_METADATA = booleanPreferencesKey("ytdlp_embed_metadata")
        val EMBED_CHAPTERS = booleanPreferencesKey("ytdlp_embed_chapters")
        val SPLIT_CHAPTERS = booleanPreferencesKey("ytdlp_split_chapters")
        val SPONSOR_BLOCK_MODE = stringPreferencesKey("ytdlp_sponsorblock_mode")
        val SPONSOR_BLOCK_CATS = stringSetPreferencesKey("ytdlp_sponsorblock_cats")
        val DOWNLOAD_PLAYLIST = booleanPreferencesKey("ytdlp_download_playlist")
        val FILENAME_TEMPLATE = stringPreferencesKey("ytdlp_filename_template")
        val RESTRICT_FILENAMES = booleanPreferencesKey("ytdlp_restrict_filenames")
        val SPEED_LIMIT = stringPreferencesKey("ytdlp_speed_limit")
        val CONCURRENT_FRAGMENTS = intPreferencesKey("ytdlp_concurrent_fragments")
        val GEO_BYPASS = booleanPreferencesKey("ytdlp_geo_bypass")
        val USE_BROWSER_COOKIES = booleanPreferencesKey("ytdlp_use_cookies")
        val CUSTOM_FLAGS = stringPreferencesKey("ytdlp_custom_flags")

        // FFmpeg Remux & Transcode Options
        val FFMPEG_ENABLED = booleanPreferencesKey("ffmpeg_enabled")
        val FFMPEG_PRESET = stringPreferencesKey("ffmpeg_preset")
        val FFMPEG_MODE = stringPreferencesKey("ffmpeg_mode")
        val FFMPEG_CONTAINER = stringPreferencesKey("ffmpeg_container")
        val FFMPEG_VIDEO_CODEC = stringPreferencesKey("ffmpeg_video_codec")
        val FFMPEG_QUALITY_CRF = stringPreferencesKey("ffmpeg_quality_crf")
        val FFMPEG_ENCODE_SPEED = stringPreferencesKey("ffmpeg_encode_speed")
        val FFMPEG_RESOLUTION_CAP = stringPreferencesKey("ffmpeg_resolution_cap")
        val FFMPEG_AUDIO_CODEC = stringPreferencesKey("ffmpeg_audio_codec")
        val FFMPEG_AUDIO_BITRATE = stringPreferencesKey("ffmpeg_audio_bitrate")
        val FFMPEG_DOWNMIX_STEREO = booleanPreferencesKey("ffmpeg_downmix_stereo")
        val FFMPEG_FASTSTART_MP4 = booleanPreferencesKey("ffmpeg_faststart_mp4")
        val FFMPEG_REMOVE_SOURCE = booleanPreferencesKey("ffmpeg_remove_source")
        val FFMPEG_CUSTOM_FLAGS = stringPreferencesKey("ffmpeg_custom_flags")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            accentPalette = prefs[Keys.ACCENT_PALETTE]
                ?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
                ?: AccentPalette.CORAL,
            customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: 0xFFFFB5A0L,
            backgroundStyle = prefs[Keys.BACKGROUND_STYLE]
                ?.let { runCatching { BackgroundStyle.valueOf(it) }.getOrNull() }
                ?: BackgroundStyle.DEFAULT,
            customBackgroundHex = prefs[Keys.CUSTOM_BACKGROUND_HEX] ?: 0xFF1A2538L,
            buttonColorStyle = prefs[Keys.BUTTON_COLOR_STYLE]
                ?.let { runCatching { ButtonColorStyle.valueOf(it) }.getOrNull() }
                ?: ButtonColorStyle.MATCH_ACCENT,
            customButtonHex = prefs[Keys.CUSTOM_BUTTON_HEX] ?: 0xFF8AB4FFL,
            cardStyle = prefs[Keys.CARD_STYLE]
                ?.let { runCatching { CardStyle.valueOf(it) }.getOrNull() }
                ?: CardStyle.DEFAULT,
            preferredPlayerMode = prefs[Keys.PREFERRED_PLAYER_MODE]
                ?.let { runCatching { PreferredPlayerMode.valueOf(it) }.getOrNull() }
                ?: PreferredPlayerMode.INTERNAL,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            downloadFolder = prefs[Keys.DOWNLOAD_FOLDER] ?: "Movies/VideoSaver",
            downloadFolderUri = prefs[Keys.DOWNLOAD_FOLDER_URI]?.takeIf { it.isNotBlank() },
            wifiAutoUpdate = prefs[Keys.WIFI_AUTO_UPDATE] ?: true,
            engineLastUpdated = prefs[Keys.ENGINE_LAST_UPDATED] ?: "Dec 11, 2026",
            cookiesLastSyncedAt = prefs[Keys.COOKIES_LAST_SYNCED_AT],
            ytDlp = readYtDlpOptions(prefs),
            ffmpeg = readFfmpegOptions(prefs)
        )
    }

    private fun readYtDlpOptions(prefs: Preferences): YtDlpOptions {
        val defaults = YtDlpOptions()
        val sponsorCats = prefs[Keys.SPONSOR_BLOCK_CATS]
            ?.mapNotNull { name -> runCatching { SponsorBlockCategory.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?: defaults.sponsorBlockCategories

        return YtDlpOptions(
            videoContainer = prefs[Keys.VIDEO_CONTAINER]
                ?.let { runCatching { VideoContainer.valueOf(it) }.getOrNull() }
                ?: defaults.videoContainer,
            videoCodec = prefs[Keys.VIDEO_CODEC]
                ?.let { runCatching { VideoCodec.valueOf(it) }.getOrNull() }
                ?: defaults.videoCodec,
            audioFormat = prefs[Keys.AUDIO_FORMAT]
                ?.let { runCatching { AudioFormat.valueOf(it) }.getOrNull() }
                ?: defaults.audioFormat,
            audioBitrate = prefs[Keys.AUDIO_BITRATE]
                ?.let { runCatching { AudioBitrate.valueOf(it) }.getOrNull() }
                ?: defaults.audioBitrate,
            remuxOnly = prefs[Keys.REMUX_ONLY] ?: defaults.remuxOnly,
            includeSubtitles = prefs[Keys.INCLUDE_SUBTITLES] ?: defaults.includeSubtitles,
            autoGeneratedSubs = prefs[Keys.AUTO_GENERATED_SUBS] ?: defaults.autoGeneratedSubs,
            embedSubtitles = prefs[Keys.EMBED_SUBTITLES] ?: defaults.embedSubtitles,
            subtitleLanguage = prefs[Keys.SUBTITLE_LANGUAGE]
                ?.let { runCatching { SubtitleLanguage.valueOf(it) }.getOrNull() }
                ?: defaults.subtitleLanguage,
            subtitleFormat = prefs[Keys.SUBTITLE_FORMAT]
                ?.let { runCatching { SubtitleFormat.valueOf(it) }.getOrNull() }
                ?: defaults.subtitleFormat,
            saveCoverPicture = prefs[Keys.SAVE_COVER_PICTURE] ?: defaults.saveCoverPicture,
            embedMetadata = prefs[Keys.EMBED_METADATA] ?: defaults.embedMetadata,
            embedChapters = prefs[Keys.EMBED_CHAPTERS] ?: defaults.embedChapters,
            splitChapters = prefs[Keys.SPLIT_CHAPTERS] ?: defaults.splitChapters,
            sponsorBlockMode = prefs[Keys.SPONSOR_BLOCK_MODE]
                ?.let { runCatching { SponsorBlockMode.valueOf(it) }.getOrNull() }
                ?: defaults.sponsorBlockMode,
            sponsorBlockCategories = sponsorCats,
            downloadPlaylist = prefs[Keys.DOWNLOAD_PLAYLIST] ?: defaults.downloadPlaylist,
            filenameTemplate = prefs[Keys.FILENAME_TEMPLATE]
                ?.let { runCatching { FilenameTemplate.valueOf(it) }.getOrNull() }
                ?: defaults.filenameTemplate,
            restrictFilenames = prefs[Keys.RESTRICT_FILENAMES] ?: defaults.restrictFilenames,
            speedLimit = prefs[Keys.SPEED_LIMIT]
                ?.let { runCatching { SpeedLimit.valueOf(it) }.getOrNull() }
                ?: defaults.speedLimit,
            concurrentFragments = prefs[Keys.CONCURRENT_FRAGMENTS] ?: defaults.concurrentFragments,
            geoBypass = prefs[Keys.GEO_BYPASS] ?: defaults.geoBypass,
            useBrowserCookies = prefs[Keys.USE_BROWSER_COOKIES] ?: defaults.useBrowserCookies,
            customFlags = prefs[Keys.CUSTOM_FLAGS] ?: defaults.customFlags
        )
    }

    private fun readFfmpegOptions(prefs: Preferences): FfmpegOptions {
        val defaults = FfmpegOptions()
        return FfmpegOptions(
            enabled = prefs[Keys.FFMPEG_ENABLED] ?: defaults.enabled,
            preset = prefs[Keys.FFMPEG_PRESET]
                ?.let { runCatching { FfmpegPreset.valueOf(it) }.getOrNull() }
                ?: defaults.preset,
            mode = prefs[Keys.FFMPEG_MODE]
                ?.let { runCatching { FfmpegMode.valueOf(it) }.getOrNull() }
                ?: defaults.mode,
            outputContainer = prefs[Keys.FFMPEG_CONTAINER]
                ?.let { runCatching { FfmpegContainer.valueOf(it) }.getOrNull() }
                ?: defaults.outputContainer,
            videoCodec = prefs[Keys.FFMPEG_VIDEO_CODEC]
                ?.let { runCatching { FfmpegVideoCodec.valueOf(it) }.getOrNull() }
                ?: defaults.videoCodec,
            qualityCrf = prefs[Keys.FFMPEG_QUALITY_CRF]
                ?.let { runCatching { FfmpegQualityCrf.valueOf(it) }.getOrNull() }
                ?: defaults.qualityCrf,
            encodeSpeed = prefs[Keys.FFMPEG_ENCODE_SPEED]
                ?.let { runCatching { FfmpegEncodeSpeed.valueOf(it) }.getOrNull() }
                ?: defaults.encodeSpeed,
            resolutionCap = prefs[Keys.FFMPEG_RESOLUTION_CAP]
                ?.let { runCatching { FfmpegResolutionCap.valueOf(it) }.getOrNull() }
                ?: defaults.resolutionCap,
            audioCodec = prefs[Keys.FFMPEG_AUDIO_CODEC]
                ?.let { runCatching { FfmpegAudioCodec.valueOf(it) }.getOrNull() }
                ?: defaults.audioCodec,
            audioBitrate = prefs[Keys.FFMPEG_AUDIO_BITRATE]
                ?.let { runCatching { FfmpegAudioBitrate.valueOf(it) }.getOrNull() }
                ?: defaults.audioBitrate,
            downmixStereo = prefs[Keys.FFMPEG_DOWNMIX_STEREO] ?: defaults.downmixStereo,
            fastStartMp4 = prefs[Keys.FFMPEG_FASTSTART_MP4] ?: defaults.fastStartMp4,
            removeSourceAfterConvert = prefs[Keys.FFMPEG_REMOVE_SOURCE] ?: defaults.removeSourceAfterConvert,
            customFlags = prefs[Keys.FFMPEG_CUSTOM_FLAGS] ?: defaults.customFlags
        )
    }

    private fun writeYtDlpOptions(prefs: MutablePreferences, updated: YtDlpOptions) {
        prefs[Keys.VIDEO_CONTAINER] = updated.videoContainer.name
        prefs[Keys.VIDEO_CODEC] = updated.videoCodec.name
        prefs[Keys.AUDIO_FORMAT] = updated.audioFormat.name
        prefs[Keys.AUDIO_BITRATE] = updated.audioBitrate.name
        prefs[Keys.REMUX_ONLY] = updated.remuxOnly
        prefs[Keys.INCLUDE_SUBTITLES] = updated.includeSubtitles
        prefs[Keys.AUTO_GENERATED_SUBS] = updated.autoGeneratedSubs
        prefs[Keys.EMBED_SUBTITLES] = updated.embedSubtitles
        prefs[Keys.SUBTITLE_LANGUAGE] = updated.subtitleLanguage.name
        prefs[Keys.SUBTITLE_FORMAT] = updated.subtitleFormat.name
        prefs[Keys.SAVE_COVER_PICTURE] = updated.saveCoverPicture
        prefs[Keys.EMBED_METADATA] = updated.embedMetadata
        prefs[Keys.EMBED_CHAPTERS] = updated.embedChapters
        prefs[Keys.SPLIT_CHAPTERS] = updated.splitChapters
        prefs[Keys.SPONSOR_BLOCK_MODE] = updated.sponsorBlockMode.name
        prefs[Keys.SPONSOR_BLOCK_CATS] = updated.sponsorBlockCategories.map { it.name }.toSet()
        prefs[Keys.DOWNLOAD_PLAYLIST] = updated.downloadPlaylist
        prefs[Keys.FILENAME_TEMPLATE] = updated.filenameTemplate.name
        prefs[Keys.RESTRICT_FILENAMES] = updated.restrictFilenames
        prefs[Keys.SPEED_LIMIT] = updated.speedLimit.name
        prefs[Keys.CONCURRENT_FRAGMENTS] = updated.concurrentFragments
        prefs[Keys.GEO_BYPASS] = updated.geoBypass
        prefs[Keys.USE_BROWSER_COOKIES] = updated.useBrowserCookies
        prefs[Keys.CUSTOM_FLAGS] = updated.customFlags
    }

    private fun writeFfmpegOptions(prefs: MutablePreferences, updated: FfmpegOptions) {
        prefs[Keys.FFMPEG_ENABLED] = updated.enabled
        prefs[Keys.FFMPEG_PRESET] = updated.preset.name
        prefs[Keys.FFMPEG_MODE] = updated.mode.name
        prefs[Keys.FFMPEG_CONTAINER] = updated.outputContainer.name
        prefs[Keys.FFMPEG_VIDEO_CODEC] = updated.videoCodec.name
        prefs[Keys.FFMPEG_QUALITY_CRF] = updated.qualityCrf.name
        prefs[Keys.FFMPEG_ENCODE_SPEED] = updated.encodeSpeed.name
        prefs[Keys.FFMPEG_RESOLUTION_CAP] = updated.resolutionCap.name
        prefs[Keys.FFMPEG_AUDIO_CODEC] = updated.audioCodec.name
        prefs[Keys.FFMPEG_AUDIO_BITRATE] = updated.audioBitrate.name
        prefs[Keys.FFMPEG_DOWNMIX_STEREO] = updated.downmixStereo
        prefs[Keys.FFMPEG_FASTSTART_MP4] = updated.fastStartMp4
        prefs[Keys.FFMPEG_REMOVE_SOURCE] = updated.removeSourceAfterConvert
        prefs[Keys.FFMPEG_CUSTOM_FLAGS] = updated.customFlags
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.dataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setCustomAccentHex(argbHex: Long) {
        context.dataStore.edit {
            it[Keys.CUSTOM_ACCENT_HEX] = argbHex
            it[Keys.ACCENT_PALETTE] = AccentPalette.CUSTOM.name
        }
    }

    suspend fun setBackgroundStyle(style: BackgroundStyle) {
        context.dataStore.edit { it[Keys.BACKGROUND_STYLE] = style.name }
    }

    suspend fun setCustomBackgroundHex(argbHex: Long) {
        context.dataStore.edit {
            it[Keys.CUSTOM_BACKGROUND_HEX] = argbHex
            it[Keys.BACKGROUND_STYLE] = BackgroundStyle.CUSTOM.name
        }
    }

    suspend fun setButtonColorStyle(style: ButtonColorStyle) {
        context.dataStore.edit { it[Keys.BUTTON_COLOR_STYLE] = style.name }
    }

    suspend fun setCustomButtonHex(argbHex: Long) {
        context.dataStore.edit {
            it[Keys.CUSTOM_BUTTON_HEX] = argbHex
            it[Keys.BUTTON_COLOR_STYLE] = ButtonColorStyle.CUSTOM.name
        }
    }

    suspend fun setCardStyle(style: CardStyle) {
        context.dataStore.edit { it[Keys.CARD_STYLE] = style.name }
    }

    suspend fun setPreferredPlayerMode(mode: PreferredPlayerMode) {
        context.dataStore.edit { it[Keys.PREFERRED_PLAYER_MODE] = mode.name }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setDownloadFolder(folder: String, folderUri: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DOWNLOAD_FOLDER] = folder
            if (!folderUri.isNullOrBlank()) {
                prefs[Keys.DOWNLOAD_FOLDER_URI] = folderUri
            } else {
                prefs.remove(Keys.DOWNLOAD_FOLDER_URI)
            }
        }
    }

    suspend fun setWifiAutoUpdate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_AUTO_UPDATE] = enabled }
    }

    suspend fun setEngineLastUpdated(dateLabel: String) {
        context.dataStore.edit { it[Keys.ENGINE_LAST_UPDATED] = dateLabel }
    }

    suspend fun setCookiesLastSyncedAt(timestampMillis: Long?) {
        context.dataStore.edit { prefs ->
            if (timestampMillis != null) {
                prefs[Keys.COOKIES_LAST_SYNCED_AT] = timestampMillis
            } else {
                prefs.remove(Keys.COOKIES_LAST_SYNCED_AT)
            }
        }
    }

    suspend fun clearCookiesLastSyncedAt() {
        setCookiesLastSyncedAt(null)
    }

    suspend fun updateYtDlpOptions(transform: (YtDlpOptions) -> YtDlpOptions) {
        context.dataStore.edit { prefs ->
            val current = readYtDlpOptions(prefs)
            writeYtDlpOptions(prefs, transform(current))
        }
    }

    suspend fun resetYtDlpOptions() {
        updateYtDlpOptions { YtDlpOptions() }
    }

    suspend fun updateFfmpegOptions(transform: (FfmpegOptions) -> FfmpegOptions) {
        context.dataStore.edit { prefs ->
            val current = readFfmpegOptions(prefs)
            writeFfmpegOptions(prefs, transform(current))
        }
    }

    suspend fun resetFfmpegOptions(keepEnabled: Boolean = true) {
        updateFfmpegOptions { FfmpegOptions(enabled = keepEnabled) }
    }

    suspend fun resetAllSettings() {
        val defaults = UserPreferences(hasCompletedOnboarding = true)
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = defaults.themeMode.name
            prefs[Keys.ACCENT_PALETTE] = defaults.accentPalette.name
            prefs[Keys.CUSTOM_ACCENT_HEX] = defaults.customAccentHex
            prefs[Keys.BACKGROUND_STYLE] = defaults.backgroundStyle.name
            prefs[Keys.CUSTOM_BACKGROUND_HEX] = defaults.customBackgroundHex
            prefs[Keys.BUTTON_COLOR_STYLE] = defaults.buttonColorStyle.name
            prefs[Keys.CUSTOM_BUTTON_HEX] = defaults.customButtonHex
            prefs[Keys.CARD_STYLE] = defaults.cardStyle.name
            prefs[Keys.PREFERRED_PLAYER_MODE] = defaults.preferredPlayerMode.name
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
            prefs[Keys.DOWNLOAD_FOLDER] = defaults.downloadFolder
            prefs.remove(Keys.DOWNLOAD_FOLDER_URI)
            prefs[Keys.WIFI_AUTO_UPDATE] = defaults.wifiAutoUpdate
            writeYtDlpOptions(prefs, defaults.ytDlp)
            writeFfmpegOptions(prefs, defaults.ffmpeg)
        }
    }
}
